# QuestClaimTest.java · FC-YD-100-003

[원본](../../../backend/src/test/java/com/wuxiamate/quest/QuestClaimTest.java) · [작업 기록](../README.md)

타인과 분리된 잔액을 검증한다. 캐릭터에 회원별 잔액과 다음 경지 표시에 사용한다.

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
	void promotesExactlyOnceAtOneThousand() {
		var key = selectDaily("d-focus-30");
		jdbcTemplate.update("INSERT INTO user_growth(user_id, inner_power, realm_code) VALUES (?, 980, 'SAMRYU')",
// … 기존 구현 생략
		var replay = service.claim(id, "d-focus-30", key);
		assertThat(replay.promotion()).isNull();
		assertThat(replay.growth()).isEqualTo(result.growth());
	}
// 수정 · 타인과 분리된 잔액을 검증한다

	@Test
	void reloadsOnlyMyGrowth() throws Exception {
		train();
		var claim = service.claim(id, available(), request);
		assertThat(get("/api/growth", cookie(owner), 200).path("data").path("innerPower").asInt())
				.isEqualTo(claim.reward());
		assertThat(get("/api/growth", cookie(user()), 200).path("data").path("innerPower").asInt()).isZero();
		get("/api/growth", null, 401);
	}
}
```
