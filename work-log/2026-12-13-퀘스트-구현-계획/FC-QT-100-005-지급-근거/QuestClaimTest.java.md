# QuestClaimTest.java · FC-QT-100-005-지급-근거

[원본](../../../backend/src/test/java/com/wuxiamate/quest/QuestClaimTest.java) · [작업 기록](../README.md)

근거 필드의 존재와 실제 저장 오류의 롤백을 검증한다. 지급 지표 보존과 성장 저장 실패 롤백 검증에 사용한다.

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
	void serializesTwoDevicesAndSettlementAndReplaysAfterExpiry() throws Exception {
		var sid = train();
		String code = available();
// … 기존 구현 생략
			assertThat(growthService.summary(id).innerPower()).isEqualTo(amount + settlement.get().amount());
			assertThat(jdbcTemplate.queryForObject("""
					SELECT COUNT(*) FROM quest_claims c JOIN inner_power_ledger l ON l.quest_claim_id=c.id
					WHERE c.user_id=? AND l.amount=c.reward AND c.claimed_at=l.created_at
// 수정 · 근거 필드의 존재와 실제 저장 오류의 롤백을 검증한다
					AND JSON_CONTAINS_PATH(c.progress, 'all', '$.metric', '$.goal', '$.current')
					AND l.entry_type='QUEST_REWARD' AND c.progress NOT LIKE '%비밀%'
					""", Integer.class, id.toString())).isEqualTo(1);
			assertThat(questService.board(id).daily().quests()).anyMatch(q -> q.id().equals(code) && q.status()==Status.CLAIMED);
			testClock.set(start.plusSeconds(86400));
			assertThat(post(a, code, 200).path("data").path("granted").asBoolean()).isFalse();
// … 기존 구현 생략
	void paysFixedCatalogAmountOnSolarTerm() {
		for (int i = 0; i < 64; i++) {
			if (questService.board(id).daily().quests().stream().anyMatch(q -> q.id().equals("d-focus-30"))) {
// … 기존 구현 생략
			id = owner.getId();
		}
		throw new AssertionError("순공 30분 과제 미선정");
	}

	/**
	 * 1. 성장 행의 버전 증가가 실패하도록 테스트 회원의 버전 한계 설정
	 * 2. 실제 DB 갱신 오류 전파 후 수령 기록과 원장에 미완료 지급이 남지 않는지 검증
	 */
	@Test
	void restoresLedgerAndClaimWhenGrowthUpdateFails() {
		train();
		String code = available();
		jdbcTemplate.update("INSERT INTO user_growth (user_id, version) VALUES (?, ?)", id.toString(), Integer.MAX_VALUE);
		assertThatThrownBy(() -> questService.claim(id, code, request))
				.isInstanceOf(org.springframework.dao.DataAccessException.class);
		assertThat(growthService.summary(id).todayPower()).isZero();
		assertThat(questService.board(id).daily().quests())
				.anyMatch(item -> item.id().equals(code) && item.status() == Status.CLAIMABLE);
	}
}
```
