# QuestClaimTest.java · FC-QT-100-004-복수-목표

[원본](../../../backend/src/test/java/com/wuxiamate/quest/QuestClaimTest.java) · [작업 기록](../README.md)

동일 지표의 두 과제가 하나의 회차로 각각 지급되는지 확인한다. 한 회차로 순공 30분·90분 동시 달성과 개별 지급 검증에 사용한다.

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
	void restoresLedgerAndClaimWhenGrowthUpdateFails() {
		train();
		String code = available();
// … 기존 구현 생략
		assertThat(growthService.summary(id).todayPower()).isZero();
		assertThat(questService.board(id).daily().quests())
				.anyMatch(item -> item.id().equals(code) && item.status() == Status.CLAIMABLE);
	}
// 수정 · 동일 지표의 두 과제가 하나의 회차로 각각 지급되는지 확인한다

	/**
	 * 1. 일일 순공 30분과 90분 과제가 함께 선정된 기간 선택
	 * 2. 90분 종료 회차 하나로 두 과제를 각각 수령하고 합계 60 확인
	 */
	@Test
	void paysSeparateGoalsForOneMetric() {
		for (int offset = 0; offset < 180; offset++) {
			testClock.set(start.plusSeconds(86400L * offset + 10800));
			var page = questService.board(id).daily();
			if (page.quests().stream().filter(item -> item.id().startsWith("d-focus-")).count() != 2) continue;
			session(owner, 1, "ENDED", testClock.instant().minusSeconds(5400), testClock.instant());
			var key = new ClaimRequest(QuestPeriod.DAILY, page.periodStart(), page.catalogVersion());
			assertThat(questService.claim(id, "d-focus-30", key).reward()).isEqualTo(20);
			assertThat(questService.claim(id, "d-focus-90", key).reward()).isEqualTo(40);
			assertThat(growthService.summary(id).todayPower()).isEqualTo(60);
			return;
		}
		throw new AssertionError("순공 과제 동시 선정 실패");
	}
}
```
