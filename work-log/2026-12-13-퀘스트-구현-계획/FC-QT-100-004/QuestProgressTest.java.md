# QuestProgressTest.java · FC-QT-100-004

[원본](../../../backend/src/test/java/com/wuxiamate/quest/QuestProgressTest.java) · [작업 기록](../README.md)

자동 종료와 실제 DB의 시간·목표·메모·입장 조건을 검증한다. 종료일 기준 주간·일일 진행 지표 23개 계산에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```java
// 추가 · 자동 종료와 실제 DB의 시간·목표·메모·입장 조건을 검증한다
package com.wuxiamate.quest;

import static com.wuxiamate.quest.enums.QuestMetric.*;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.wuxiamate.quest.service.QuestProgress;
import com.wuxiamate.support.FocusDataApiTestSupport;
import com.wuxiamate.user.service.DailyGoalService;

class QuestProgressTest extends FocusDataApiTestSupport {
	@Autowired QuestProgress progress;
	@Autowired DailyGoalService goals;
	private final Instant midnight = Instant.parse("2026-12-06T15:00:00Z");

	@Test
	void usesOneEndedSessionAtATimeAndHistoricalGoals() {
		testClock.set(midnight);
		var owner = user();
		var id = owner.getId();
		session(user(), 1, "ENDED", midnight, midnight.plusSeconds(7200));
		session(owner, 1, "ENDED", midnight, midnight.plusSeconds(900));
		session(owner, 2, "ENDED", midnight, midnight.plusSeconds(900));
		session(owner, 3, "ENDED", midnight, midnight.plusSeconds(1799));
		session(owner, 4, "ACTIVE", midnight, null);
		var now = midnight.plusSeconds(86000);
		assertThat(progress.calculate(id, now).values()).containsOnly(0);
		String subject = UUID.randomUUID().toString();
		String exam = UUID.randomUUID().toString();
		jdbcTemplate.update("INSERT INTO subjects(id,user_id,name,color_key) VALUES (?,?,'과목','INK')",
				subject, id.toString());
		jdbcTemplate.update("INSERT INTO exams(id,user_id,name,exam_date,deleted_at) VALUES (?,?,'시험',CURRENT_DATE,NOW())",
				exam, id.toString());
		int[] starts = {8 * 3600 + 3599, 9 * 3600, 12 * 3600, 21 * 3600 - 1, 21 * 3600};
		int[] durations = {1800, 3599, 3600, 5399, 5400};
		String[] places = {"CAVE", "CHAMBER", "WATERFALL", "PAVILION", "YARD"};
		for (int i = 0; i < starts.length; i++) {
			var start = midnight.plusSeconds(starts[i]);
			var sid = session(owner, 5 + i, "ENDED", start, start.plusSeconds(durations[i]));
			jdbcTemplate.update("UPDATE focus_sessions SET place_code=?, subject_id=?, exam_id=?, note=? WHERE id=?",
					places[i], subject, i == 1 ? exam : null, i == 2 ? "메모" : "  ", sid.toString());
			if (i == 0) jdbcTemplate.update("""
					UPDATE focus_sessions SET kind='SECLUSION',target_seconds=7200,end_reason='PAUSE_TIMEOUT'
					WHERE id=?
					""", sid.toString());
		}
		var values = progress.calculate(id, now);
		assertThat(values).hasSize(23).containsEntry(todayMinutes, 329).containsEntry(weekMinutes, 329)
				.containsEntry(todaySessions, 1).containsEntry(weekSessions, 1)
				.containsEntry(todayBreathing, 4).containsEntry(weekBreathing, 4)
				.containsEntry(todayMorning, 1).containsEntry(weekMorning, 1).containsEntry(weekNight, 1)
				.containsEntry(weekLong60, 3).containsEntry(weekLong90, 1)
				.containsEntry(weekSubjects, 1).containsEntry(weekExamSessions, 1)
				.containsEntry(todayNotes, 1).containsEntry(weekNotes, 1).containsEntry(weekDays, 1)
				.containsEntry(todayGoal, 1).containsEntry(weekGoalDays, 1)
				.containsEntry(placeCave, 1).containsEntry(placeChamber, 1)
				.containsEntry(placeWaterfall, 1).containsEntry(placePavilion, 1).containsEntry(weekTogether, 0);
		assertThat(progress.calculate(id, now.plusSeconds(86400))).containsEntry(weekGoalDays, 0);
		goals.saveToday(id, (short) 330);
		assertThat(progress.calculate(id, now)).containsEntry(todayGoal, 0);
		goals.saveToday(id, (short) 300);
		assertThat(progress.calculate(id, now.plusSeconds(86400))).containsEntry(weekGoalDays, 1).containsEntry(todayGoal, 0);
	}

	@Test
	void countsReentryIndependentlyOfTraining() {
		var owner = user();
		String room = UUID.randomUUID().toString();
		jdbcTemplate.update("INSERT INTO study_rooms(id, host_id, name) VALUES (?, ?, '검증')", room, owner.getId().toString());
		try {
			for (int offset : new int[]{-10, 0, 10}) {
				jdbcTemplate.update("""
						INSERT INTO room_participations(id, room_id, user_id, joined_at, left_at, leave_reason)
						VALUES (UUID(), ?, ?, ?, ?, 'LEFT')
						""", room, owner.getId().toString(), utc(midnight.plusSeconds(offset)), utc(midnight.plusSeconds(offset+5)));
			}
			assertThat(progress.calculate(owner.getId(), midnight.plusSeconds(60))).containsEntry(weekTogether, 2);
		} finally {
			jdbcTemplate.update("DELETE FROM room_participations WHERE room_id=?", room);
			jdbcTemplate.update("DELETE FROM study_rooms WHERE id=?", room);
		}
	}
}
```
