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

/** 종료일과 입장일에 따라 일일·주간 퀘스트 진행량 집계 */
@Service
@RequiredArgsConstructor
public class QuestProgress {
	private final QuestDao questDao;
	private final AppTime appTime;
	private final DailyGoalService dailyGoalService;

	// ------------------------------------------------------------
	// 1. 수련·참여와 목표 달성 집계
	// ------------------------------------------------------------

	/**
	 * 1. 한국 월요일부터 오늘까지 끝난 인정 회차를 한 번에 조회
	 * 2. 시작 시각으로 아침·밤 분류 후 종료일에 종류·장소·장시간·시험·메모 반영
	 * 3. 과목과 날짜는 중복 제거, 순공은 초 단위 합산 후 분으로 절사
	 * 4. 방 참여는 별도 조회, 날짜별 목표 이력이 없으면 오늘에만 기본값 적용
	 */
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
		values.put(weekTogether, questDao.entries(userId, from, to));

		var history = new TreeMap<LocalDate, Integer>();
		dailyGoalService.getHistory(userId).forEach(goal -> history.put(goal.effectiveFrom(), goal.goalMinutes() * 60));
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
