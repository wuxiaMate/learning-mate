package com.wuxiamate.statistics.service;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.statistics.dao.FocusStatisticsDao;
import com.wuxiamate.statistics.dao.FocusStatisticsDao.Segment;
import com.wuxiamate.statistics.dto.response.FocusStatisticsResponse;
import com.wuxiamate.statistics.dto.response.FocusStatisticsResponse.Breakdown;
import com.wuxiamate.statistics.dto.response.FocusStatisticsResponse.Day;
import com.wuxiamate.statistics.dto.response.FocusStatisticsResponse.Subject;
import com.wuxiamate.statistics.dto.response.FocusStatisticsResponse.TimeBucket;
import com.wuxiamate.subject.enums.SubjectColor;
import com.wuxiamate.user.dto.UserDailyGoal;
import com.wuxiamate.user.dto.response.DailyGoalResponse;
import com.wuxiamate.user.service.DailyGoalService;

import lombok.RequiredArgsConstructor;

/** 실제 집중 구간과 목표 이력을 한국 날짜 단위로 집계하는 서비스 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FocusStatisticsService {
	private static final int HOURS_PER_BUCKET = 6;
	private static final int BUCKET_COUNT = 24 / HOURS_PER_BUCKET;
	private static final int MAX_DAILY_ROWS = 366;
	private static final int STREAK_WINDOW_DAYS = 60;

	private final AppTime appTime;
	private final DailyGoalService dailyGoalService;
	private final FocusStatisticsDao focusStatisticsDao;

	// ------------------------------------------------------------
	// 1. 오늘 및 기간 통계 조회
	// ------------------------------------------------------------

	/**
	 * 1. 서비스 시각에서 한국 날짜 기준 오늘 확정
	 * 2. 오늘 하루를 기간 통계와 동일한 기준으로 집계하고 일별 행 반환
	 */
	public Day today(UUID userId) {
		LocalDate today = appTime.today();
		return collect(userId, today, today, null, null, today).days().getFirst();
	}

	/**
	 * 연속 수련일
	 * 1. 기준일부터 60일씩 거슬러 올라가며 일별 순공과 그날 적용된 목표 비교
	 * 2. 기준일은 아직 못 채웠어도 끊지 않고 그 전날부터 계산
	 * 3. 목표를 못 채웠거나 목표 적용 전인 날에서 중단하고 그때까지의 일수 반환
	 */
	public int streakDays(UUID userId, LocalDate date) {
		int streak = 0;
		for (LocalDate to = date;; to = to.minusDays(STREAK_WINDOW_DAYS)) {
			var days = collect(userId, to.minusDays(STREAK_WINDOW_DAYS - 1), to, null, null, date).days();
			for (Day day : days.reversed()) {
				if (Boolean.TRUE.equals(day.goalAchieved())) {
					streak++;
				} else if (!day.date().equals(date)) {
					return streak;
				}
			}
		}
	}

	/**
	 * 1. 시작·종료일 순서, 저장 가능 날짜 범위, 상세일 범위 검증 (400 VALIDATION_FAILED)
	 * 2. 표시 월이 없으면 최대 366일 허용, 있으면 해당 월 1일이며 조회 기간과 겹치는지 검증 (400 VALIDATION_FAILED)
	 * 3. 검증한 기간과 표시 범위를 확정해 통계 집계
	 */
	public FocusStatisticsResponse range(UUID userId, LocalDate from, LocalDate to, LocalDate detailDate,
			LocalDate calendarMonth) {
		if (from.isAfter(to) || from.getYear() < 1000 || !to.isBefore(LocalDate.of(9999, 12, 31))
				|| (detailDate != null && (detailDate.isBefore(from) || detailDate.isAfter(to)))) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		}
		if (calendarMonth == null) {
			if (ChronoUnit.DAYS.between(from, to) >= MAX_DAILY_ROWS) {
				throw new BusinessException(ErrorCode.VALIDATION_FAILED);
			}
		} else if (calendarMonth.getDayOfMonth() != 1 || calendarMonth.isAfter(to)
				|| calendarMonth.with(TemporalAdjusters.lastDayOfMonth()).isBefore(from)) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		}
		return collect(userId, from, to, detailDate, calendarMonth, appTime.today());
	}

	/**
	 * 1. 한국 날짜 양끝을 시작 포함·종료 제외 UTC 구간으로 변환하고 확정 집중 구간 조회
	 * 2. 집중 구간을 조회 범위와 자정 경계에서 잘라 일별 순공에 합산
	 * 3. 상세일을 지정하면 해당 날짜만, 생략하면 전체 기간을 과목과 시간대에 합산
	 * 4. 표시 월이 있으면 일별 행만 해당 월로 제한하고, 기간 전체 합계와 상세 범위는 유지
	 */
	private FocusStatisticsResponse collect(UUID userId, LocalDate from, LocalDate to,
			LocalDate detailDate, LocalDate calendarMonth, LocalDate today) {
		Instant start = appTime.dayRange(from).from();
		Instant end = appTime.dayRange(to).to();
		Map<LocalDate, Long> dailySeconds = new HashMap<>();
		Map<SubjectKey, Long> subjectSeconds = new HashMap<>();
		long[] bucketSeconds = new long[BUCKET_COUNT];
		for (Segment segment : focusStatisticsDao.findFocusSegments(userId, start, end)) {
			Instant cursor = segment.start().isAfter(start) ? segment.start() : start;
			Instant segmentEnd = segment.end().isBefore(end) ? segment.end() : end;
			while (cursor.isBefore(segmentEnd)) {
				LocalDate date = appTime.dateAt(cursor);
				var day = appTime.dayRange(date);
				Instant sliceEnd = segmentEnd.isBefore(day.to()) ? segmentEnd : day.to();
				long seconds = Duration.between(cursor, sliceEnd).getSeconds();
				dailySeconds.merge(date, seconds, Long::sum);
				if (detailDate == null || detailDate.equals(date)) {
					var subject = new SubjectKey(segment.subjectId(), segment.subjectName(), segment.colorKey());
					subjectSeconds.merge(subject, seconds, Long::sum);
					addTimeBuckets(date, cursor, sliceEnd, day, bucketSeconds);
				}
				cursor = sliceEnd;
			}
		}
		LocalDate visibleFrom = from;
		LocalDate visibleTo = to;
		if (calendarMonth != null) {
			var monthEnd = calendarMonth.with(TemporalAdjusters.lastDayOfMonth());
			visibleFrom = calendarMonth.isAfter(from) ? calendarMonth : from;
			visibleTo = monthEnd.isBefore(to) ? monthEnd : to;
		}
		var days = makeDays(visibleFrom, visibleTo, today, dailyGoalService.getHistory(userId), dailySeconds);
		long total = dailySeconds.values().stream().mapToLong(Long::longValue).sum();
		var subjects = subjectSeconds.entrySet().stream()
				.map(entry -> entry.getKey().withSeconds(entry.getValue()))
				.sorted(Comparator.comparingLong(Subject::focusSeconds).reversed().thenComparing(Subject::name))
				.toList();
		List<TimeBucket> buckets = new ArrayList<>(BUCKET_COUNT);
		for (int i = 0; i < BUCKET_COUNT; i++) {
			buckets.add(new TimeBucket(i * HOURS_PER_BUCKET, (i + 1) * HOURS_PER_BUCKET, bucketSeconds[i]));
		}
		long detailTotal = detailDate == null ? total : dailySeconds.getOrDefault(detailDate, 0L);
		return new FocusStatisticsResponse(from, to, calendarMonth, total, days,
				new Breakdown(detailDate, detailTotal, subjects, buckets));
	}

	/**
	 * 1. 한국 시각 0시부터 6시간 단위로 집계 경계 계산, 마지막 경계는 다음 날 0시 사용
	 * 2. 각 시간대와 집중 구간이 실제로 겹치는 초만 해당 시간대에 합산
	 */
	private void addTimeBuckets(LocalDate date, Instant from, Instant to, AppTime.DayRange day, long[] seconds) {
		Instant bucketStart = day.from();
		for (int i = 0; i < BUCKET_COUNT; i++) {
			int nextHour = (i + 1) * HOURS_PER_BUCKET;
			Instant bucketEnd = nextHour == 24 ? day.to() : appTime.atTime(date, LocalTime.of(nextHour, 0));
			Instant start = from.isAfter(bucketStart) ? from : bucketStart;
			Instant end = to.isBefore(bucketEnd) ? to : bucketEnd;
			if (start.isBefore(end)) {
				seconds[i] += Duration.between(start, end).getSeconds();
			}
			bucketStart = bucketEnd;
		}
	}

	/**
	 * 1. 날짜를 순회하며 적용 시작일이 해당 날짜 이하인 최신 목표 선택
	 * 2. 오늘에 적용 가능한 이력이 없으면 기본 목표 사용, 미래 또는 첫 목표 적용 전 과거 날짜는 목표 생략
	 * 3. 기록이 없는 날의 순공은 0초, 적용 목표가 있는 날은 달성률 반올림과 목표 달성 여부 계산
	 */
	private List<Day> makeDays(LocalDate from, LocalDate to, LocalDate today, List<DailyGoalResponse> history,
			Map<LocalDate, Long> seconds) {
		List<Day> days = new ArrayList<>();
		int nextGoal = 0;
		Integer applied = null;
		for (LocalDate date = from; !date.isAfter(to); date = date.plusDays(1)) {
			while (nextGoal < history.size() && !history.get(nextGoal).effectiveFrom().isAfter(date)) {
				applied = history.get(nextGoal++).goalMinutes() * 60;
			}
			Integer goal = date.isAfter(today) ? null : applied;
			if (goal == null && date.equals(today)) {
				goal = UserDailyGoal.DEFAULT_MINUTES * 60;
			}
			long focus = seconds.getOrDefault(date, 0L);
			days.add(new Day(date, focus, goal,
					goal == null ? null : Math.round(100.0 * focus / goal),
					goal == null ? null : focus >= goal));
		}
		return days;
	}

	/** 과목 식별자로 이름이 같은 별도 과목을 구분하는 집계 키 */
	private record SubjectKey(UUID id, String name, SubjectColor color) {
		/** 1. 과목 이름이 비어 있으면 미지정으로 표시하고 집계 초를 포함한 응답 행 반환 */
		Subject withSeconds(long seconds) {
			return new Subject(id, name == null ? "과목 없음" : name, color, seconds);
		}
	}
}
