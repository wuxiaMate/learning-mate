# RankingApiTest.java · FC-ST-900-009

[원본](../../../backend/src/test/java/com/wuxiamate/ranking/RankingApiTest.java) · [작업 기록](../README.md)

같은 정각 집계 중복 발행 거부와 다음 시간의 점수를 검증한다. 정각 집계 전후의 퀘스트 점수 보존 검증에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```java
package com.wuxiamate.ranking;
// … 기존 구현 생략
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
// … 기존 구현 생략
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.Map;
// … 기존 구현 생략
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.UUID;
import java.util.concurrent.Executors;
// … 기존 구현 생략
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
	private JsonNode sendQuestRequest(String auth, String method, String path, Object body) throws Exception {
		var mapper = JsonMapper.builder().build();
		var request = HttpRequest.newBuilder(uri(path)).header("Cookie", auth).header("Content-Type", "application/json")
// … 기존 구현 생략
		var response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
		assertThat(response.statusCode()).as(response.body()).isIn(200, 201);
		return mapper.readTree(response.body()).path("data");
	}
// 수정 · 같은 정각 집계 중복 발행 거부와 다음 시간의 점수를 검증한다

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
```
