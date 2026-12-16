# QuestProgress.java · 선언부-주석

[원본](../../../backend/src/main/java/com/wuxiamate/quest/service/QuestProgress.java) · [작업 기록](../README.md)

종료일과 입장일에 따라 일일·주간 퀘스트 진행량 집계 역할을 선언에 명시했다. 퀘스트와 수련록·성장 연동 흐름의 선언부 주석 정리에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```java
package com.wuxiamate.quest.service;
// … 기존 구현 생략
import static com.wuxiamate.quest.enums.QuestMetric.*;
// … 기존 구현 생략
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
// … 기존 구현 생략
import org.springframework.stereotype.Service;
// … 기존 구현 생략
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.quest.dao.QuestDao;
import com.wuxiamate.quest.enums.QuestMetric;
import com.wuxiamate.user.dto.UserDailyGoal;
import com.wuxiamate.user.service.DailyGoalService;

import lombok.RequiredArgsConstructor;

// 수정 · 종료일과 입장일에 따라 일일·주간 퀘스트 진행량 집계 역할을 선언에 명시했다
/** 종료일과 입장일에 따라 일일·주간 퀘스트 진행량 집계 */
@Service
@RequiredArgsConstructor
public class QuestProgress {
	private final QuestDao questDao;
	private final AppTime appTime;
	private final DailyGoalService dailyGoalService;

	public Map<QuestMetric, Integer> calculate(UUID userId, Instant now) {
		LocalDate today = appTime.dateAt(now);
		Instant from = appTime.dayRange(appTime.weekStartAt(now)).from();
		Instant to = appTime.dayRange(today).to();
		var values = new EnumMap<QuestMetric, Integer>(QuestMetric.class);
		for (var metric : QuestMetric.values()) values.put(metric, 0);
		var seconds = new HashMap<LocalDate, Integer>();
		var subjects = new HashSet<UUID>();
		for (var row : questDao.sessions(userId, from, to)) {
			LocalDate end = appTime.dateAt(row.endedAt());
			LocalDate start = appTime.dateAt(row.startedAt());
			boolean daily = end.equals(today);
			boolean retreat = row.kind().equals("SECLUSION");
			seconds.merge(end, row.seconds(), Integer::sum);
			if (row.subjectId() != null) subjects.add(row.subjectId());
			values.merge(retreat ? weekSessions : weekBreathing, 1, Integer::sum);
			if (daily) values.merge(retreat ? todaySessions : todayBreathing, 1, Integer::sum);
			if (row.startedAt().isBefore(appTime.atTime(start, LocalTime.of(9, 0)))) {
				values.merge(weekMorning, 1, Integer::sum);
				if (daily) values.merge(todayMorning, 1, Integer::sum);
			}
			if (!row.startedAt().isBefore(appTime.atTime(start, LocalTime.of(21, 0)))) {
				values.merge(weekNight, 1, Integer::sum);
			}
			if (row.note()) {
				values.merge(weekNotes, 1, Integer::sum);
				if (daily) values.merge(todayNotes, 1, Integer::sum);
// … 기존 구현 생략
		values.put(todayMinutes, seconds.getOrDefault(today, 0) / 60);
		values.put(weekMinutes, seconds.values().stream().mapToInt(Integer::intValue).sum() / 60);
		values.put(weekDays, seconds.size());
		values.put(weekSubjects, subjects.size());
		values.put(weekTogether, questDao.entries(userId, from, to));

		var history = new TreeMap<LocalDate, Integer>();
		dailyGoalService.getHistory(userId).forEach(goal -> history.put(goal.effectiveFrom(), goal.goalMinutes() * 60));
		seconds.forEach((day, total) -> {
			var applied = history.floorEntry(day);
			if (applied == null && !day.equals(today)) return;
			if (total >= (applied == null ? UserDailyGoal.DEFAULT_MINUTES * 60 : applied.getValue())) {
				values.merge(weekGoalDays, 1, Integer::sum);
```
