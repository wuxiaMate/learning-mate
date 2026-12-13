# QuestClaimTest.java · 선언부-주석

[원본](../../../backend/src/test/java/com/wuxiamate/quest/QuestClaimTest.java) · [작업 기록](../README.md)

실데이터 기반 수령 중복 방지와 원장·성장 반영 검증 역할을 선언에 명시했다. 퀘스트와 수련록·성장 연동 흐름의 선언부 주석 정리에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```java
package com.wuxiamate.quest;
// … 기존 구현 생략
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
// … 기존 구현 생략
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
// … 기존 구현 생략
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;
// … 기존 구현 생략
import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.growth.service.GrowthService;
import com.wuxiamate.growth.service.SessionRewardService;
import com.wuxiamate.quest.dto.request.ClaimRequest;
import com.wuxiamate.quest.dto.response.QuestBoard.Status;
import com.wuxiamate.quest.enums.QuestPeriod;
import com.wuxiamate.quest.service.QuestService;
import com.wuxiamate.support.FocusDataApiTestSupport;
import com.wuxiamate.user.dto.User;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

// 수정 · 실데이터 기반 수령 중복 방지와 원장·성장 반영 검증 역할을 선언에 명시했다
/** 실데이터 기반 수령 중복 방지와 원장·성장 반영 검증 */
class QuestClaimTest extends FocusDataApiTestSupport {
	@Autowired
	QuestService questService;
	@Autowired
	GrowthService growthService;
	@Autowired
	SessionRewardService sessionRewardService;
	@Autowired
	TransactionTemplate transactionTemplate;

	private final Instant start = Instant.parse("2026-12-06T15:00:00Z");
	private final LocalDate monday = LocalDate.of(2026, 12, 7);
	private final ClaimRequest request = new ClaimRequest(QuestPeriod.DAILY, monday, "v1");
	private User owner;
	private UUID id;

	// ------------------------------------------------------------
	// 1. 수령 요청 준비
	// ------------------------------------------------------------

	/** 1. 고정 시각과 일반 회원을 준비하고 당일 수령 시각 설정 */
	@BeforeEach
	void create() {
		testClock.set(start);
		owner = user();
		id = owner.getId();
		testClock.set(start.plusSeconds(10800));
	}

	/** 1. 메모를 포함한 종료 회차 생성 후 식별자 반환 */
	private UUID train() {
		var sid = session(owner, 1, "ENDED", start, start.plusSeconds(7200));
		jdbcTemplate.update("UPDATE focus_sessions SET note='비밀' WHERE id=?", sid.toString());
		return sid;
	}

	/** 1. 선정된 일일 과제 중 수령 가능한 첫 코드 선택 */
	private String available() {
		return questService.board(id).daily().quests().stream()
				.filter(q -> q.status() == Status.CLAIMABLE).findFirst().orElseThrow().id();
	}

	/** 1. 임의 지급액을 포함해 수령 요청 후 예상 HTTP 상태와 응답 본문 확인 */
	private JsonNode post(String cookie, String code, int status) throws Exception {
		var call = HttpRequest.newBuilder(uri("/api/quests/" + code + "/claim"))
				.header("Cookie", cookie).header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString("""
						{"periodType":"DAILY","periodStart":"2026-12-07","catalogVersion":"v1","reward":9999}
// … 기존 구현 생략
		assertThat(response.statusCode()).as(response.body()).isEqualTo(status);
		return JsonMapper.builder().build().readTree(response.body());
	}

	// ------------------------------------------------------------
	// 2. 동시성·권한·롤백
	// ------------------------------------------------------------

	/**
	 * 1. 두 세션의 수령과 출관 정산 동시 시작
	 * 2. 최초 지급 여부·원장·잔액 대조 및 만료 후 재시도 검증
	 */
	@Test
	void serializesTwoDevicesAndSettlementAndReplaysAfterExpiry() throws Exception {
		var sid = train();
		String code = available();
		String a = cookie(owner);
// … 기존 구현 생략
		var ready = new CountDownLatch(1);
		try (var pool = Executors.newFixedThreadPool(3)) {
			var one = pool.submit(() -> { ready.await(); return post(a, code, 200).path("data"); });
			var two = pool.submit(() -> { ready.await(); return post(b, code, 200).path("data"); });
			var settlement = pool.submit(() -> { ready.await(); return sessionRewardService.settle(id, sid); });
			ready.countDown();
			var first = one.get();
			var second = two.get();
			assertThat(first.path("granted")).isNotEqualTo(second.path("granted"));
			assertThat(first.path("claimedAt")).isEqualTo(second.path("claimedAt"));
			int amount = first.path("reward").asInt();
			assertThat(amount).isBetween(10, 40);
			assertThat(growthService.summary(id).innerPower()).isEqualTo(amount + settlement.get().amount());
			assertThat(jdbcTemplate.queryForObject("""
					SELECT COUNT(*) FROM quest_claims c JOIN inner_power_ledger l ON l.quest_claim_id=c.id
					WHERE c.user_id=? AND l.amount=c.reward AND c.claimed_at=l.created_at
					AND l.entry_type='QUEST_REWARD' AND c.progress NOT LIKE '%비밀%'
					""", Integer.class, id.toString())).isEqualTo(1);
			assertThat(questService.board(id).daily().quests()).anyMatch(q -> q.id().equals(code) && q.status()==Status.CLAIMED);
			testClock.set(start.plusSeconds(86400));
			assertThat(post(a, code, 200).path("data").path("granted").asBoolean()).isFalse();
		}
	}

	/** 1. 미달·미선정·타 계정·목록 변경·만료 요청 거부와 잔액 불변 확인 */
	@Test
	void rejectsIncompleteUnselectedExpiredAndForeignClaims() throws Exception {
		var auth = cookie(owner);
		var code = questService.board(id).daily().quests().getFirst().id();
		assertThat(post(auth, code, 409).path("error").path("code").asString()).isEqualTo("QUEST_NOT_COMPLETED");
		post(auth, "d-unknown", 404);
		train();
		String available = available();
		assertThatThrownBy(() -> questService.claim(user().getId(), available, request)).isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> questService.claim(id, available, new ClaimRequest(QuestPeriod.DAILY, monday, "v2")))
				.isInstanceOf(BusinessException.class);
		testClock.set(start.plusSeconds(86400));
		assertThat(post(auth, available, 409).path("error").path("code").asString()).isEqualTo("QUEST_EXPIRED");
		assertThat(growthService.summary(id).innerPower()).isZero();
	}

	/** 1. 외부 트랜잭션 롤백 후 수령·원장·잔액 복구 및 재시도 확인 */
	@Test
	void rollsBackAllThreeWritesTogether() {
		train();
		String code = available();
		transactionTemplate.executeWithoutResult(status -> {
			assertThat(questService.claim(id, code, request).granted()).isTrue();
			status.setRollbackOnly();
		});
		assertThat(growthService.summary(id).innerPower()).isZero();
		for (String table : new String[]{"quest_claims", "inner_power_ledger"}) {
			assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE user_id=?",
					Integer.class, id.toString())).isZero();
		}
		assertThat(questService.claim(id, code, request).granted()).isTrue();
	}

	/** 1. 메모 과제가 뽑힌 날짜의 삭제·재작성과 수령 후 삭제를 구분해 검증 */
	@Test
	void changingNoteBeforeAndAfterClaim() {
		var sid = train();
		for (int offset = 0; offset < 100; offset++) {
			testClock.set(start.plusSeconds(86400L * offset + 10800));
			var page = questService.board(id).daily();
			if (page.quests().stream().noneMatch(q -> q.id().equals("d-note"))) continue;
			jdbcTemplate.update("UPDATE focus_sessions SET started_at=?, ended_at=?, note=NULL WHERE id=?",
					utc(testClock.instant().minusSeconds(7200)), utc(testClock.instant()), sid.toString());
			var key = new ClaimRequest(QuestPeriod.DAILY, page.periodStart(), "v1");
			assertThatThrownBy(() -> questService.claim(id, "d-note", key)).isInstanceOf(BusinessException.class);
			jdbcTemplate.update("UPDATE focus_sessions SET note='재작성' WHERE id=?", sid.toString());
			assertThat(questService.claim(id, "d-note", key).granted()).isTrue();
			jdbcTemplate.update("UPDATE focus_sessions SET note=NULL WHERE id=?", sid.toString());
			assertThat(questService.board(id).daily().quests())
					.anyMatch(q -> q.id().equals("d-note") && q.status() == Status.CLAIMED && q.current() == 1);
			return;
		}
		throw new AssertionError("메모 과제 미선정");
	}

	// ------------------------------------------------------------
	// 3. 성장과 지급일
	// ------------------------------------------------------------

	/** 1. 지정 과제가 선정된 날짜로 시계를 옮겨 30분 회차와 요청 생성 */
	private ClaimRequest selectDaily(String code) {
		for (int offset = 0; offset < 100; offset++) {
			testClock.set(start.plusSeconds(86400L * offset + 10800));
			var page = questService.board(id).daily();
			if (page.quests().stream().anyMatch(q -> q.id().equals(code))) {
				session(owner, 1, "ENDED", testClock.instant().minusSeconds(1800), testClock.instant());
				return new ClaimRequest(QuestPeriod.DAILY, page.periodStart(), page.catalogVersion());
			}
		}
		throw new AssertionError(code);
	}

	/** 1. 내공 980에서 20을 지급한 뒤 같은 요청의 중복 승급 차단 확인 */
	@Test
	void promotesExactlyOnceAtOneThousand() {
		var key = selectDaily("d-focus-30");
		jdbcTemplate.update("INSERT INTO user_growth(user_id, inner_power, realm_code) VALUES (?, 980, 'SAMRYU')",
				id.toString());
		var result = questService.claim(id, "d-focus-30", key);
		assertThat(result.growth().innerPower()).isEqualTo(1000);
		assertThat(result.promotion().name()).isEqualTo("IRYU");
		var replay = questService.claim(id, "d-focus-30", key);
		assertThat(replay.promotion()).isNull();
		assertThat(replay.growth()).isEqualTo(result.growth());
	}

	/** 1. 재로그인 잔액 복구와 타 계정·미인증 분리 확인 */
	@Test
	void reloadsOnlyMyGrowth() throws Exception {
		train();
		var claim = questService.claim(id, available(), request);
		assertThat(get("/api/growth", cookie(owner), 200).path("data").path("innerPower").asInt())
				.isEqualTo(claim.reward());
		assertThat(get("/api/growth", cookie(user()), 200).path("data").path("innerPower").asInt()).isZero();
		get("/api/growth", null, 401);
	}
// … 기존 구현 생략
	void includesWeeklyRewardOnlyOnThePaymentDay() {
		for (int offset = 0; offset < 50; offset++) {
			var day = start.plusSeconds(offset * 604800L);
			testClock.set(day.plusSeconds(86400));
			var page = questService.board(id).weekly();
			if (page.quests().stream().noneMatch(q -> q.id().equals("w-focus-300"))) continue;
			var sid = session(owner, 1, "ENDED", day, day.plusSeconds(18000));
			sessionRewardService.settle(id, sid);
			var key = new ClaimRequest(QuestPeriod.WEEKLY, page.periodStart(), "v1");
			var result = questService.claim(id, "w-focus-300", key);
			assertThat(result.growth().todayPower()).isEqualTo(60);
			assertThat(result.growth().innerPower()).isEqualTo(360);
			testClock.set(day.plusSeconds(172800));
			assertThat(growthService.summary(id).todayPower()).isZero();
			return;
		}
		throw new AssertionError("주간 순공 과제 미선정");
	}

// … 기존 구현 생략
	 */
	@Test
	void paysFixedCatalogAmountOnSolarTerm() {
		for (int i = 0; i < 64; i++) {
			if (questService.board(id).daily().quests().stream().anyMatch(q -> q.id().equals("d-focus-30"))) {
				train();
				var result = questService.claim(id, "d-focus-30", request);
				assertThat(result.reward()).isEqualTo(20);
				assertThat(result.growth().todayPower()).isEqualTo(20);
				return;
			}
			owner = user();
```
