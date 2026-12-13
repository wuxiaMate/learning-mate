# QuestClaimTest.java · FC-TR-120-023

[원본](../../../backend/src/test/java/com/wuxiamate/quest/QuestClaimTest.java) · [작업 기록](../README.md)

실제 지급으로 1,000 경계를 검사한다. 경지 도달 시 최초 수령에만 승급 연출 표시에 사용한다.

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
	void changingNoteBeforeAndAfterClaim() {
		var sid = train();
		for (int offset = 0; offset < 100; offset++) {
// … 기존 구현 생략
			return;
		}
		throw new AssertionError("메모 과제 미선정");
	}
// 수정 · 실제 지급으로 1,000 경계를 검사한다

	private ClaimRequest selectDaily(String code) {
		for (int offset = 0; offset < 100; offset++) {
			testClock.set(start.plusSeconds(86400L * offset + 10800));
			var page = service.board(id).daily();
			if (page.quests().stream().anyMatch(q -> q.id().equals(code))) {
				session(owner, 1, "ENDED", testClock.instant().minusSeconds(1800), testClock.instant());
				return new ClaimRequest(QuestPeriod.DAILY, page.periodStart(), page.catalogVersion());
			}
		}
		throw new AssertionError(code);
	}

	@Test
	void promotesExactlyOnceAtOneThousand() {
		var key = selectDaily("d-focus-30");
		jdbcTemplate.update("INSERT INTO user_growth(user_id, inner_power, realm_code) VALUES (?, 980, 'SAMRYU')",
				id.toString());
		var result = service.claim(id, "d-focus-30", key);
		assertThat(result.growth().innerPower()).isEqualTo(1000);
		assertThat(result.promotion().name()).isEqualTo("IRYU");
		var replay = service.claim(id, "d-focus-30", key);
		assertThat(replay.promotion()).isNull();
		assertThat(replay.growth()).isEqualTo(result.growth());
	}
}
```
