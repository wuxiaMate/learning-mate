# QuestProgressTest.java · 선언부-주석

[원본](../../../backend/src/test/java/com/wuxiamate/quest/QuestProgressTest.java) · [작업 기록](../README.md)

실제 종료 회차와 참여 기록을 활용한 진행 지표 검증 역할을 선언에 명시했다. 퀘스트와 수련록·성장 연동 흐름의 선언부 주석 정리에 사용한다.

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

// 수정 · 실제 종료 회차와 참여 기록을 활용한 진행 지표 검증 역할을 선언에 명시했다
/** 실제 종료 회차와 참여 기록을 활용한 진행 지표 검증 */
class QuestProgressTest extends FocusDataApiTestSupport {
	@Autowired
	QuestProgress questProgress;
	@Autowired
	DailyGoalService dailyGoalService;
	private final Instant midnight = Instant.parse("2026-12-06T15:00:00Z");

	// ------------------------------------------------------------
	// 1. 수련과 참여의 기간 판정
	// ------------------------------------------------------------

	/**
	 * 1. 짧은 수련과 타인 회차 제외 후 종류·시간 및 연결 정보 집계 검증
	 * 2. 과거 목표 이력과 오늘 기본값을 구분해 목표 변경 전후 비교
	 */
	@Test
	void usesOneEndedSessionAtATimeAndHistoricalGoals() {
		testClock.set(midnight);
		var owner = user();
		var id = owner.getId();
// … 기존 구현 생략
		session(owner, 2, "ENDED", midnight, midnight.plusSeconds(900));
		session(owner, 3, "ENDED", midnight, midnight.plusSeconds(1799));
		session(owner, 4, "ACTIVE", midnight, null);
		var now = midnight.plusSeconds(86000);
		assertThat(questProgress.calculate(id, now).values()).containsOnly(0);
		String subject = UUID.randomUUID().toString();
		String exam = UUID.randomUUID().toString();
		jdbcTemplate.update("INSERT INTO subjects(id,user_id,name,color_key) VALUES (?,?,'과목','INK')",
				subject, id.toString());
		jdbcTemplate.update("INSERT INTO exams(id,user_id,name,exam_date,deleted_at) VALUES (?,?,'시험',CURRENT_DATE,NOW())",
// … 기존 구현 생략
					UPDATE focus_sessions SET kind='SECLUSION',target_seconds=7200,end_reason='PAUSE_TIMEOUT'
					WHERE id=?
					""", sid.toString());
		}
		var values = questProgress.calculate(id, now);
		assertThat(values).hasSize(23).containsEntry(todayMinutes, 329).containsEntry(weekMinutes, 329)
				.containsEntry(todaySessions, 1).containsEntry(weekSessions, 1)
				.containsEntry(todayBreathing, 4).containsEntry(weekBreathing, 4)
				.containsEntry(todayMorning, 1).containsEntry(weekMorning, 1).containsEntry(weekNight, 1)
				.containsEntry(weekLong60, 3).containsEntry(weekLong90, 1)
// … 기존 구현 생략
				.containsEntry(todayNotes, 1).containsEntry(weekNotes, 1).containsEntry(weekDays, 1)
				.containsEntry(todayGoal, 1).containsEntry(weekGoalDays, 1)
				.containsEntry(placeCave, 1).containsEntry(placeChamber, 1)
				.containsEntry(placeWaterfall, 1).containsEntry(placePavilion, 1).containsEntry(weekTogether, 0);
		assertThat(questProgress.calculate(id, now.plusSeconds(86400))).containsEntry(weekGoalDays, 0);
		dailyGoalService.saveToday(id, (short) 330);
		assertThat(questProgress.calculate(id, now)).containsEntry(todayGoal, 0);
		dailyGoalService.saveToday(id, (short) 300);
		assertThat(questProgress.calculate(id, now.plusSeconds(86400))).containsEntry(weekGoalDays, 1).containsEntry(todayGoal, 0);
	}

	/** 1. 주 시작 직전과 직후의 방 입장 준비 후 새 참여만 집계하고 데이터 정리 */
	@Test
	void countsReentryIndependentlyOfTraining() {
		var owner = user();
		String room = UUID.randomUUID().toString();
		jdbcTemplate.update("INSERT INTO study_rooms(id, host_id, name) VALUES (?, ?, '검증')", room, owner.getId().toString());
// … 기존 구현 생략
						INSERT INTO room_participations(id, room_id, user_id, joined_at, left_at, leave_reason)
						VALUES (UUID(), ?, ?, ?, ?, 'LEFT')
						""", room, owner.getId().toString(), utc(midnight.plusSeconds(offset)), utc(midnight.plusSeconds(offset+5)));
			}
			assertThat(questProgress.calculate(owner.getId(), midnight.plusSeconds(60))).containsEntry(weekTogether, 2);
		} finally {
			jdbcTemplate.update("DELETE FROM room_participations WHERE room_id=?", room);
			jdbcTemplate.update("DELETE FROM study_rooms WHERE id=?", room);
		}
	}
// … 기존 구현 생략
	void assignsCrossingSessionsToTheKoreanEndDate() {
		var member = user();
		session(member, 1, "ENDED", midnight.minusSeconds(1801), midnight.minusSeconds(1));
		session(member, 2, "ENDED", midnight.minusSeconds(1800), midnight);
		session(member, 3, "ENDED", midnight.minusSeconds(1800), midnight.plusSeconds(1800));
		assertThat(questProgress.calculate(member.getId(), midnight.minusSeconds(1)))
				.containsEntry(weekMinutes, 30).containsEntry(weekNight, 1);
		assertThat(questProgress.calculate(member.getId(), midnight.plusSeconds(1800)))
				.containsEntry(todayMinutes, 90).containsEntry(weekMinutes, 90).containsEntry(weekNight, 2);
	}
}
```
