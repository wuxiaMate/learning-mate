# QuestProgressTest.java · FC-CM-000-007

[원본](../../../backend/src/test/java/com/wuxiamate/quest/QuestProgressTest.java) · [작업 기록](../README.md)

일요일 밤 시작한 회차를 종료일 기준으로 분리한다. 한국 자정 경계의 일일·주간 귀속 검증에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```java
package com.wuxiamate.quest;
// … 기존 구현 생략
import static com.wuxiamate.quest.enums.QuestMetric.*;
import static org.assertj.core.api.Assertions.assertThat;
// … 기존 구현 생략
import java.time.Instant;
import java.util.UUID;
// … 기존 구현 생략
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
// … 기존 구현 생략
import com.wuxiamate.quest.service.QuestProgress;
import com.wuxiamate.support.FocusDataApiTestSupport;
import com.wuxiamate.user.service.DailyGoalService;
// … 기존 구현 생략
class QuestProgressTest extends FocusDataApiTestSupport {
// … 기존 구현 생략
	void countsReentryIndependentlyOfTraining() {
		var owner = user();
		String room = UUID.randomUUID().toString();
// … 기존 구현 생략
			jdbcTemplate.update("DELETE FROM room_participations WHERE room_id=?", room);
			jdbcTemplate.update("DELETE FROM study_rooms WHERE id=?", room);
		}
	}
// 수정 · 일요일 밤 시작한 회차를 종료일 기준으로 분리한다

	/**
	 * 1. 일요일 밤에 시작해 월요일 경계 직전·정각·이후에 끝낸 세 회차 준비
	 * 2. 한국 종료일에 따라 주간 순공과 밤 수련 횟수 분리 검증
	 */
	@Test
	void assignsCrossingSessionsToTheKoreanEndDate() {
		var member = user();
		session(member, 1, "ENDED", midnight.minusSeconds(1801), midnight.minusSeconds(1));
		session(member, 2, "ENDED", midnight.minusSeconds(1800), midnight);
		session(member, 3, "ENDED", midnight.minusSeconds(1800), midnight.plusSeconds(1800));
		assertThat(progress.calculate(member.getId(), midnight.minusSeconds(1)))
				.containsEntry(weekMinutes, 30).containsEntry(weekNight, 1);
		assertThat(progress.calculate(member.getId(), midnight.plusSeconds(1800)))
				.containsEntry(todayMinutes, 90).containsEntry(weekMinutes, 90).containsEntry(weekNight, 2);
	}
}
```
