package com.wuxiamate.statistics.dto.response;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.wuxiamate.subject.enums.SubjectColor;

/** 한국 날짜 기준의 전체 기간 합계, 일별 행과 선택 범위 상세 */
public record FocusStatisticsResponse(
		LocalDate from, LocalDate to, LocalDate calendarMonth, long totalFocusSeconds,
		List<Day> days, Breakdown breakdown) {

	/** 날짜별 확정 순공과 적용 목표, 목표가 없는 날의 달성 수치는 빈 값 */
	public record Day(LocalDate date, long focusSeconds, Integer goalSeconds,
			Long achievementPercent, Boolean goalAchieved) {
	}

	/** 과목·시간대별 순공, 상세 날짜가 없으면 전체 조회 기간 기준 */
	public record Breakdown(LocalDate date, long focusSeconds, List<Subject> subjects, List<TimeBucket> timeBuckets) {
	}

	/** 과목별 순공과 표시 색상, 미지정 그룹의 과목 식별자는 빈 값 */
	public record Subject(UUID subjectId, String name, SubjectColor colorKey, long focusSeconds) {
	}

	/** 한국 시각 기준 시작 포함·종료 제외 시간대와 순공 초 */
	public record TimeBucket(int fromHour, int toHour, long focusSeconds) {
	}
}
