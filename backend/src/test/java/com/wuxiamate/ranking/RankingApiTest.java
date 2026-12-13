package com.wuxiamate.ranking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.Map;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.UUID;
import java.util.concurrent.Executors;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import com.wuxiamate.growth.service.SessionRewardService;
import com.wuxiamate.ranking.dao.RankingDao;
import com.wuxiamate.ranking.service.RankingSnapshotService;
import com.wuxiamate.support.FocusDataApiTestSupport;
import com.wuxiamate.user.dto.User;

/** MySQL 랭킹 집계·발행·순위 조회 통합 검증 */
class RankingApiTest extends FocusDataApiTestSupport {
	private static final Instant MONDAY = Instant.parse("2026-12-06T15:00:00Z");
	private static final Instant FIRST_RUN = MONDAY.plus(1, ChronoUnit.HOURS);
	private static final String API = "/api/rankings/hwasan?period=";

	@Autowired
	private RankingSnapshotService rankingSnapshotService;
	@Autowired
	private SessionRewardService sessionRewardService;
	@MockitoSpyBean
	private RankingDao rankingDao;

	// ------------------------------------------------------------
	// 1. 집계 시각 및 배치 검증 데이터 정리
	// ------------------------------------------------------------

	/** 1. 한국 날짜 기준 월요일 첫 주간 집계 시각으로 고정 */
	@BeforeEach
	void setTime() {
		testClock.set(FIRST_RUN);
	}

	/** 1. 이 테스트에서 사용한 시간 슬롯의 집계만 정리 */
	@AfterEach
	void deleteRuns() {
		jdbcTemplate.update("DELETE FROM ranking_snapshot_runs WHERE hour_slot IN (?, ?, ?)",
				utc(FIRST_RUN), utc(FIRST_RUN.plus(1, ChronoUnit.HOURS)),
				utc(FIRST_RUN.plus(7, ChronoUnit.DAYS).plus(1, ChronoUnit.HOURS)));
	}

	// ------------------------------------------------------------
	// 2. 노출 범위, 주간 경계와 집계 무결성 검증
	// ------------------------------------------------------------

	/**
	 * 1. 공동 순위, 고정 표시 위치, 개발용·탈퇴 계정 제외 여부 확인
	 * 2. 내 순위의 신규 진입과 다음 집계의 상승 폭, 상위 목록과 내 주변 목록의 중복 제거 검증
	 * 3. 탈퇴 후 순위표 제외와 완전 삭제 후 스냅숏 정리 검증
	 */
	@Test
	void keepsTiedRanksStableAndDeduplicatesTheViewerWindow() throws Exception {
		var viewer = user();
		String auth = cookie(viewer);
		power(viewer, 850);
		for (int i = 0; i < 15; i++) {
			power(user(), i <= 1 ? 1000 : 990 - i * 10);
		}
		var admin = user();
		power(admin, 9999);
		jdbcTemplate.update("UPDATE users SET role = 'ADMIN' WHERE id = ?", admin.getId().toString());
		var withdrawn = user();
		power(withdrawn, 9999);
		withdraw(withdrawn);

		assertThat(rankingSnapshotService.capture()).isTrue();
		assertThat(rankingSnapshotService.capture()).isFalse();
		var board = get(API + "TOTAL", auth, 200).path("data");
		assertThat(board.path("top").size()).isEqualTo(10);
		assertThat(board.path("top").get(0).path("rank").asInt()).isEqualTo(1);
		assertThat(board.path("top").get(1).path("rank").asInt()).isEqualTo(1);
		assertThat(board.path("top").get(2).path("rank").asInt()).isEqualTo(3);
		assertThat(board.path("top").get(2).path("position").asInt()).isEqualTo(3);
		assertThat(board.path("me").path("position").asInt()).isGreaterThan(10);
		assertThat(board.path("me").path("stageLabel").asString()).isEqualTo("1.6");
		assertThat(board.path("nearMe").size()).isGreaterThan(2);
		assertThat(board.path("me").path("changeType").asString()).isEqualTo("NEW");
		assertThat(board.path("me").path("rankDelta").isNull()).isTrue();
		assertThat(board.path("me").path("topPercent").asInt()).isBetween(1, 100);
		assertThat(board.path("top").toString()).doesNotContain(admin.getNickname(), withdrawn.getNickname());

		jdbcTemplate.update("UPDATE user_growth SET inner_power = 1500, realm_code = 'IRYU' WHERE user_id = ?",
				viewer.getId().toString());
		testClock.set(FIRST_RUN.plus(1, ChronoUnit.HOURS));
		assertThat(rankingSnapshotService.capture()).isTrue();
		var next = get(API + "TOTAL", auth, 200).path("data");
		assertThat(next.path("me").path("rank").asInt()).isEqualTo(1);
		assertThat(next.path("me").path("rankDelta").asInt()).isEqualTo(board.path("me").path("rank").asInt() - 1);
		assertThat(next.path("me").path("changeType").asString()).isEqualTo("UP");
		assertThat(next.path("nearMe").isEmpty()).isTrue();
		withdraw(viewer);
		var filtered = get(API + "TOTAL", auth, 200).path("data");
		assertThat(filtered.path("me").isNull()).isTrue();
		assertThat(filtered.path("top").toString()).doesNotContain(viewer.getNickname());
		accountPurgeService.purge(viewer.getId());
		assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM ranking_snapshots WHERE user_id = ?",
				Integer.class, viewer.getId().toString())).isZero();
	}

	/**
	 * 1. 집계 전 상태와 집계는 있었지만 순위가 없는 상태 구분
	 * 2. 월요일 경계를 넘는 집중 구간과 퀘스트 보상을 추가해 주간 순공·내공 귀속 검증
	 * 3. 다음 주에는 전주 순위를 노출하지 않고 누적 탭의 주간 순공만 생략하는지 확인
	 */
	@Test
	void usesTheWeekBoundaryForBothTheLedgerAndFocusAndKeepsAnEmptyRun() throws Exception {
		var member = user();
		String auth = cookie(member);
		assertThat(get(API + "WEEK", auth, 200).path("data").path("capturedAt").isNull()).isTrue();
		assertThat(rankingSnapshotService.capture()).isTrue();
		var empty = get(API + "WEEK", auth, 200).path("data");
		assertThat(empty.path("capturedAt").asString()).isEqualTo(FIRST_RUN.toString());
		assertThat(empty.path("top").isEmpty()).isTrue();
		assertThat(empty.path("me").isNull()).isTrue();
		var before = MONDAY.minus(10, ChronoUnit.MINUTES);
		var previous = session(member, 1, "ENDED", before, MONDAY.minusSeconds(60));
		sessionRewardService.settle(member.getId(), previous);
		var end = MONDAY.plus(30, ChronoUnit.MINUTES);
		var crossing = session(member, 2, "ENDED", MONDAY.minus(30, ChronoUnit.MINUTES), end);
		segment(crossing, 1, "FOCUS", MONDAY.minus(30, ChronoUnit.MINUTES), end);
		sessionRewardService.settle(member.getId(), crossing);
		questReward(member, end.plusSeconds(60));
		testClock.set(FIRST_RUN.plus(1, ChronoUnit.HOURS));
		rankingSnapshotService.capture();

		var current = get(API + "WEEK", auth, 200).path("data");
		assertThat(current.path("periodStart").asString()).isEqualTo("2026-12-07");
		assertThat(current.path("me").path("weekFocusSeconds").asLong()).isEqualTo(1800);
		assertThat(current.path("me").path("score").asLong()).isEqualTo(80);
		assertThat(current.path("me").path("changeType").asString()).isEqualTo("NEW");
		assertThat(get(API + "TOTAL", auth, 200).path("data").path("me").path("score").asLong()).isEqualTo(89);
		assertThat(get(API + "SEASON", auth, 400).path("error").path("code").asString()).isEqualTo("VALIDATION_FAILED");
		testClock.set(MONDAY.plus(7, ChronoUnit.DAYS));
		assertThat(get(API + "WEEK", auth, 200).path("data").path("capturedAt").isNull()).isTrue();
		var rankedTotal = get(API + "TOTAL", auth, 200).path("data").path("top");
		assertThat(rankedTotal.size()).isEqualTo(1);
		assertThat(rankedTotal.get(0).path("weekFocusSeconds").isNull()).isTrue();
	}

	/**
	 * 1. 같은 시간 슬롯을 동시에 집계해 한 번만 발행하는지 확인
	 * 2. 보관 기한과 정확히 일치하는 집계는 유지하고 기한을 초과한 집계만 삭제하는지 검증
	 */
	@Test
	void publishesOnlyOneConcurrentRunAndRemovesOnlyExpiredRuns() throws Exception {
		var member = user();
		String auth = cookie(member);
		power(member, 50);
		try (var executor = Executors.newFixedThreadPool(2)) {
			var results = executor.invokeAll(java.util.List.<java.util.concurrent.Callable<Boolean>>of(
					rankingSnapshotService::capture, rankingSnapshotService::capture));
			var outcomes = new ArrayList<Boolean>();
			for (var result : results) {
				outcomes.add(result.get());
			}
			assertThat(outcomes).containsExactlyInAnyOrder(true, false);
		}
		testClock.set(FIRST_RUN.plus(7, ChronoUnit.DAYS));
		assertThat(rankingSnapshotService.deleteExpired()).isZero();
		testClock.set(testClock.instant().plus(1, ChronoUnit.HOURS));
		rankingSnapshotService.capture();
		assertThat(rankingSnapshotService.deleteExpired()).isEqualTo(1);
		assertThat(get(API + "TOTAL", auth, 200).path("data").path("top").size()).isEqualTo(1);
	}

	/**
	 * 1. 첫 집계 성공 후 다음 집계에서 순위 행 저장 예외 발생
	 * 2. 실패한 배치 메타데이터의 롤백과 직전 정상 순위표 유지 검증
	 */
	@Test
	void keepsThePreviousRunWhenPublishingTheNewRunFails() throws Exception {
		var member = user();
		String auth = cookie(member);
		power(member, 50);
		rankingSnapshotService.capture();
		var failed = FIRST_RUN.plus(1, ChronoUnit.HOURS);
		testClock.set(failed);
		doThrow(new DataIntegrityViolationException("snapshot insert failed"))
				.when(rankingDao).insertRows(eq(failed), anyList());

		assertThatThrownBy(rankingSnapshotService::capture).isInstanceOf(DataIntegrityViolationException.class);
		assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM ranking_snapshot_runs WHERE hour_slot = ?",
				Integer.class, utc(failed))).isZero();
		assertThat(get(API + "TOTAL", auth, 200).path("data").path("capturedAt").asString())
				.isEqualTo(FIRST_RUN.toString());
	}

	// ------------------------------------------------------------
	// 3. 점수와 계정 상태 테스트 데이터 준비
	// ------------------------------------------------------------

	/** 1. 해당 문하생의 누적 내공 행 저장 */
	private void power(User user, long score) {
		jdbcTemplate.update("INSERT INTO user_growth (user_id, inner_power) VALUES (?, ?)",
				user.getId().toString(), score);
	}

	/** 1. 문하생을 탈퇴 신청 상태로 바꾸고 테스트 시각을 탈퇴 시각으로 기록 */
	private void withdraw(User user) {
		jdbcTemplate.update("UPDATE users SET status = 'WITHDRAWN', withdrawn_at = ? WHERE id = ?",
				utc(testClock.instant()), user.getId().toString());
	}

	/**
	 * 1. 주간 퀘스트 수령 정보와 원장 지급 행 저장
	 * 2. 누적 내공에도 같은 지급액을 반영해 누적·주간 집계의 입력 데이터 준비
	 */
	private void questReward(User user, Instant at) {
		var claim = UUID.randomUUID().toString();
		jdbcTemplate.update("""
				INSERT INTO quest_claims
				(id,user_id,period_type,period_start,quest_code,catalog_version,reward,progress,claimed_at)
				VALUES (?,?,'WEEKLY','2026-12-07','test-claim','test',20,JSON_OBJECT(),?)
				""", claim, user.getId().toString(), utc(at));
		jdbcTemplate.update("""
				INSERT INTO inner_power_ledger (id,user_id,entry_type,amount,quest_claim_id,created_at)
				VALUES (?,?,'QUEST_REWARD',20,?,?)
				""", UUID.randomUUID().toString(), user.getId().toString(), claim, utc(at));
		jdbcTemplate.update("UPDATE user_growth SET inner_power = inner_power + 20 WHERE user_id = ?",
				user.getId().toString());
	}

	// ------------------------------------------------------------
	// 3. 수련과 퀘스트의 실제 지급 경로
	// ------------------------------------------------------------

	/**
	 * 1. 일반 회원 로그인 후 입관과 출관, 메모 수정, 선정된 퀘스트 지급 요청
	 * 2. 다음 정각 집계에서 누적·주간 점수를 출관과 퀘스트 지급액의 합과 대조
	 */
	@Test
	void includesRealQuestRewardInBothRankings() throws Exception {
		var member = user();
		String auth = cookie(member);
		int amount = earnQuestReward(auth);
		testClock.set(FIRST_RUN.plusSeconds(3600));
		assertThat(rankingSnapshotService.capture()).isTrue();
		for (String period : new String[]{"TOTAL", "WEEK"}) {
			var me = get(API + period, auth, 200).path("data").path("me");
			assertThat(me.path("score").asInt()).isEqualTo(30 + amount);
		}
	}

	/**
	 * 1. 고정 시계로 운기 조식 시작 후 30분 경과 및 마지막 정상 접속 시각 설정
	 * 2. 출관과 메모 저장 후 지급 가능한 첫 항목 수령
	 * 3. 같은 요청을 반복해 추가 지급이 없음을 확인하고 확정 금액 반환
	 */
	private int earnQuestReward(String auth) throws Exception {
		var device = UUID.randomUUID();
		var started = sendQuestRequest(auth, "POST", "/api/sessions", Map.of("clientKey", UUID.randomUUID(),
				"clientDeviceId", device, "kind", "BREATHING", "title", "검증", "placeCode", "PAVILION",
				"startedAt", testClock.instant().toString()));
		var id = started.path("id").asString();
		testClock.set(testClock.instant().plusSeconds(1800));
		jdbcTemplate.update("UPDATE focus_sessions SET last_seen_at=? WHERE id=?", utc(testClock.instant()), id);
		sendQuestRequest(auth, "POST", "/api/sessions/" + id + "/end",
				Map.of("clientDeviceId", device, "endedAt", testClock.instant().toString()));
		sendQuestRequest(auth, "PATCH", "/api/records/" + id, Map.of("title", "검증", "note", "복습"));
		var daily = get("/api/quests", auth, 200).path("data").path("daily");
		for (var quest : daily.path("quests")) {
			if (!quest.path("status").asString().equals("CLAIMABLE")) continue;
			var path = "/api/quests/" + quest.path("id").asString() + "/claim";
			var body = Map.of("periodType", "DAILY", "periodStart", daily.path("periodStart").asString(),
					"catalogVersion", daily.path("catalogVersion").asString());
			var claim = sendQuestRequest(auth, "POST", path, body);
			assertThat(claim.path("granted").asBoolean()).isTrue();
			assertThat(sendQuestRequest(auth, "POST", path, body).path("granted").asBoolean()).isFalse();
			int amount = claim.path("reward").asInt();
			assertThat(get("/api/growth", auth, 200).path("data").path("todayPower").asInt()).isEqualTo(30 + amount);
			return amount;
		}
		throw new AssertionError("수령 가능한 퀘스트 없음");
	}

	/** 1. 로그인 쿠키와 JSON 본문 전송 후 성공 상태 검증 및 응답 데이터 반환 */
	private JsonNode sendQuestRequest(String auth, String method, String path, Object body) throws Exception {
		var mapper = JsonMapper.builder().build();
		var request = HttpRequest.newBuilder(uri(path)).header("Cookie", auth).header("Content-Type", "application/json")
				.method(method, HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body))).build();
		var response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
		assertThat(response.statusCode()).as(response.body()).isIn(200, 201);
		return mapper.readTree(response.body()).path("data");
	}

	/**
	 * 1. 지급 전 정각 집계 발행 후 같은 시간대에 수련과 퀘스트 정산
	 * 2. 같은 슬롯 재발행 거부와 기존 순위 보존 확인
	 * 3. 다음 시간대 발행 뒤 한 번만 지급한 합계 확인
	 */
	@Test
	void keepsPublishedScoresUntilTheNextHour() throws Exception {
		String auth = cookie(user());
		assertThat(rankingSnapshotService.capture()).isTrue();
		int amount = earnQuestReward(auth);
		assertThat(rankingSnapshotService.capture()).isFalse();
		assertThat(get(API + "WEEK", auth, 200).path("data").path("me").isNull()).isTrue();
		testClock.set(FIRST_RUN.plusSeconds(3600));
		assertThat(rankingSnapshotService.capture()).isTrue();
		assertThat(get(API + "WEEK", auth, 200).path("data").path("me").path("score").asInt()).isEqualTo(30 + amount);
	}
}
