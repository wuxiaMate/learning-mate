package com.wuxiamate.plan.dto.response;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import com.wuxiamate.plan.dto.PlanSeries;
import com.wuxiamate.plan.enums.PlanColor;
import com.wuxiamate.plan.enums.PlanRepeatType;

/** 반복 편집 폼을 초기화할 규칙과 버전 */
public record PlanSeriesResponse(
		UUID id, String title, UUID subjectId, String subjectName, UUID examId, String examName, PlanColor colorKey,
		LocalTime startTime, LocalTime endTime, int targetMinutes, PlanRepeatType repeatType,
		List<Integer> weekdays, LocalDate startsOn, LocalDate endsOn, int version) {

	/** 1. 분 단위 시작과 길이를 편집 화면의 시각으로 변환 */
	public static PlanSeriesResponse from(PlanSeries series) {
		var template = series.template();
		LocalTime start = LocalTime.MIDNIGHT.plusMinutes(template.startMinute());
		return new PlanSeriesResponse(series.id(), template.title(), template.subjectId(), series.subjectName(),
				template.examId(), series.examName(),
				template.colorKey(), start, start.plusMinutes(template.durationMinutes()), template.targetMinutes(),
				series.repeatType(), series.weekdays(), series.startsOn(), series.endsOn(), series.version());
	}
}
