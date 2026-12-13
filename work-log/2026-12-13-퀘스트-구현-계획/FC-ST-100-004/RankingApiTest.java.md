# RankingApiTest.java · FC-ST-100-004

[원본](../../../backend/src/test/java/com/wuxiamate/ranking/RankingApiTest.java) · [작업 기록](../README.md)

HTTP로 회원의 보상을 지급하고 두 랭킹을 확인한다. 실제 출관·메모·수령 후 누적과 주간 랭킹 검증에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```java
package com.wuxiamate.ranking;
// … 기존 구현 생략
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;

// 수정 · HTTP로 회원의 보상을 지급하고 두 랭킹을 확인한다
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
// … 기존 구현 생략
import com.wuxiamate.growth.service.SessionRewardService;
import com.wuxiamate.ranking.dao.RankingDao;
import com.wuxiamate.ranking.service.RankingSnapshotService;
import com.wuxiamate.support.FocusDataApiTestSupport;
import com.wuxiamate.user.dto.User;
// … 기존 구현 생략
class RankingApiTest extends FocusDataApiTestSupport {
// … 기존 구현 생략
	private void questReward(User user, Instant at) {
		var claim = UUID.randomUUID().toString();
		jdbcTemplate.update("""
// … 기존 구현 생략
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
}
```
