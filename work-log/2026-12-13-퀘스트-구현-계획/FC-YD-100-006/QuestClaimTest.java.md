# QuestClaimTest.java · FC-YD-100-006

[원본](../../../backend/src/test/java/com/wuxiamate/quest/QuestClaimTest.java) · [작업 기록](../README.md)

주간 보상 수령일의 합계를 검증한다. 한국 날짜별 지급 원장으로 연무장 오늘 내공 표시에 사용한다.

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
// … 기존 구현 생략
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
// … 기존 구현 생략
class QuestClaimTest extends FocusDataApiTestSupport {
// … 기존 구현 생략
	void reloadsOnlyMyGrowth() throws Exception {
		train();
		var claim = service.claim(id, available(), request);
// … 기존 구현 생략
				.isEqualTo(claim.reward());
		assertThat(get("/api/growth", cookie(user()), 200).path("data").path("innerPower").asInt()).isZero();
		get("/api/growth", null, 401);
	}
// 수정 · 주간 보상 수령일의 합계를 검증한다

	/** 1. 전날 끝난 회차의 주간 보상을 다음 날에만 합산하고 자정에 초기화 검증 */
	@Test
	void includesWeeklyRewardOnlyOnThePaymentDay() {
		for (int offset = 0; offset < 50; offset++) {
			var day = start.plusSeconds(offset * 604800L);
			testClock.set(day.plusSeconds(86400));
			var page = service.board(id).weekly();
			if (page.quests().stream().noneMatch(q -> q.id().equals("w-focus-300"))) continue;
			var sid = session(owner, 1, "ENDED", day, day.plusSeconds(18000));
			sessions.settle(id, sid);
			var key = new ClaimRequest(QuestPeriod.WEEKLY, page.periodStart(), "v1");
			var result = service.claim(id, "w-focus-300", key);
			assertThat(result.growth().todayPower()).isEqualTo(60);
			assertThat(result.growth().innerPower()).isEqualTo(360);
			testClock.set(day.plusSeconds(172800));
			assertThat(growth.summary(id).todayPower()).isZero();
			return;
		}
		throw new AssertionError("주간 순공 과제 미선정");
	}
}
```
