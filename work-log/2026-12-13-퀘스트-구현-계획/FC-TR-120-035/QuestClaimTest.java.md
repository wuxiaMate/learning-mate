# QuestClaimTest.java · FC-TR-120-035

[원본](../../../backend/src/test/java/com/wuxiamate/quest/QuestClaimTest.java) · [작업 기록](../README.md)

대설 당일 퀘스트 금액과 원장을 검증한다. 절기 안내에서 퀘스트 제외와 정액 지급 검증에 사용한다.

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
	void includesWeeklyRewardOnlyOnThePaymentDay() {
		for (int offset = 0; offset < 50; offset++) {
			var day = start.plusSeconds(offset * 604800L);
// … 기존 구현 생략
			return;
		}
		throw new AssertionError("주간 순공 과제 미선정");
	}
// 수정 · 대설 당일 퀘스트 금액과 원장을 검증한다

	/**
	 * 1. 대설 당일에 순공 30분 과제가 선정된 일반 회원 준비
	 * 2. 퀘스트 정액 20과 지급 원장 합계가 동일함을 검증
	 */
	@Test
	void paysFixedCatalogAmountOnSolarTerm() {
		for (int i = 0; i < 64; i++) {
			if (service.board(id).daily().quests().stream().anyMatch(q -> q.id().equals("d-focus-30"))) {
				train();
				var result = service.claim(id, "d-focus-30", request);
				assertThat(result.reward()).isEqualTo(20);
				assertThat(result.growth().todayPower()).isEqualTo(20);
				return;
			}
			owner = user();
			id = owner.getId();
		}
		throw new AssertionError("순공 30분 과제 미선정");
	}
}
```
