package com.wuxiamate.plan.dto.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.wuxiamate.plan.dto.Plan;
import com.wuxiamate.plan.enums.PlanColor;

/** 일정에서 편집할 계획과 연결 대상 이름 */
public record PlanResponse(
		UUID id, UUID seriesId, LocalDate occurrenceDate, boolean detached, String title,
		UUID subjectId, String subjectName, UUID examId, String examName, PlanColor colorKey,
		Instant startsAt, Instant endsAt, int targetMinutes, int version, boolean seriesStopped) {

	/** 1. 조회 모델에서 편집에 사용할 필드 반환 */
	public static PlanResponse from(Plan plan) {
		return new PlanResponse(plan.id(), plan.seriesId(), plan.occurrenceDate(), plan.detached(),
				plan.title(), plan.subjectId(), plan.subjectName(), plan.examId(), plan.examName(), plan.colorKey(),
				plan.startsAt(), plan.endsAt(), plan.targetMinutes(), plan.version(), plan.seriesStopped());
	}
}
