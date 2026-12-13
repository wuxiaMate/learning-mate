# QuestProgress.java · FC-QT-100-004

[원본](../../../backend/src/main/java/com/wuxiamate/quest/service/QuestProgress.java) · [작업 기록](../README.md)

한 주 회차와 목표 이력을 모아 일일·주간 수치를 함께 집계한다. 종료일 기준 주간·일일 진행 지표 23개 계산에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```java
// 추가 · 한 주 회차와 목표 이력을 모아 일일·주간 수치를 함께 집계한다
package com.wuxiamate.quest.service;

import static com.wuxiamate.quest.enums.QuestMetric.*;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.quest.dao.QuestDao;
import com.wuxiamate.quest.enums.QuestMetric;
import com.wuxiamate.user.dto.UserDailyGoal;
import com.wuxiamate.user.service.DailyGoalService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class QuestProgress {
	private final QuestDao dao;
	private final AppTime time;
	private final DailyGoalService goals;

	// 시각 조건은 입관 시각, 귀속은 출관 날짜다.
	public Map<QuestMetric, Integer> calculate(UUID userId, Instant now) {
		LocalDate today = time.dateAt(now);
		Instant from = time.dayRange(time.weekStartAt(now)).from();
		Instant to = time.dayRange(today).to();
		var values = new EnumMap<QuestMetric, Integer>(QuestMetric.class);
		for (var metric : QuestMetric.values()) values.put(metric, 0);
		var seconds = new HashMap<LocalDate, Integer>();
		var subjects = new HashSet<UUID>();
		for (var row : dao.sessions(userId, from, to)) {
			LocalDate end = time.dateAt(row.endedAt());
			LocalDate start = time.dateAt(row.startedAt());
			boolean daily = end.equals(today);
			boolean retreat = row.kind().equals("SECLUSION");
			seconds.merge(end, row.seconds(), Integer::sum);
			if (row.subjectId() != null) subjects.add(row.subjectId());
			values.merge(retreat ? weekSessions : weekBreathing, 1, Integer::sum);
			if (daily) values.merge(retreat ? todaySessions : todayBreathing, 1, Integer::sum);
			if (row.startedAt().isBefore(time.atTime(start, LocalTime.of(9, 0)))) {
				values.merge(weekMorning, 1, Integer::sum);
				if (daily) values.merge(todayMorning, 1, Integer::sum);
			}
			if (!row.startedAt().isBefore(time.atTime(start, LocalTime.of(21, 0)))) {
				values.merge(weekNight, 1, Integer::sum);
			}
			if (row.note()) {
				values.merge(weekNotes, 1, Integer::sum);
				if (daily) values.merge(todayNotes, 1, Integer::sum);
			}
			if (row.exam()) values.merge(weekExamSessions, 1, Integer::sum);
			if (row.seconds() >= 3600) values.merge(weekLong60, 1, Integer::sum);
			if (row.seconds() >= 5400) values.merge(weekLong90, 1, Integer::sum);
			switch (row.place()) {
				case "WATERFALL" -> values.merge(placeWaterfall, 1, Integer::sum);
				case "CAVE" -> values.merge(placeCave, 1, Integer::sum);
				case "CHAMBER" -> values.merge(placeChamber, 1, Integer::sum);
				case "PAVILION" -> values.merge(placePavilion, 1, Integer::sum);
			}
		}
		values.put(todayMinutes, seconds.getOrDefault(today, 0) / 60);
		values.put(weekMinutes, seconds.values().stream().mapToInt(Integer::intValue).sum() / 60);
		values.put(weekDays, seconds.size());
		values.put(weekSubjects, subjects.size());
		values.put(weekTogether, dao.entries(userId, from, to));

		var history = new TreeMap<LocalDate, Integer>();
		goals.getHistory(userId).forEach(goal -> history.put(goal.effectiveFrom(), goal.goalMinutes() * 60));
		seconds.forEach((day, total) -> {
			var applied = history.floorEntry(day);
			if (applied == null && !day.equals(today)) return;
			if (total >= (applied == null ? UserDailyGoal.DEFAULT_MINUTES * 60 : applied.getValue())) {
				values.merge(weekGoalDays, 1, Integer::sum);
				if (day.equals(today)) values.put(todayGoal, 1);
			}
		});
		return values;
	}
}
```
