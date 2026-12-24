package com.wuxiamate.plan.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.wuxiamate.plan.enums.PlanColor;

/** 계획 행과 편집·재생성 여부를 판단하는 조회 모델 */
public record Plan(
		UUID id, UUID seriesId, LocalDate occurrenceDate, boolean detached,
		String title, UUID subjectId, String subjectName, UUID examId, String examName,
		PlanColor colorKey, Instant startsAt, Instant endsAt, int targetMinutes,
		int version, Instant deletedAt, boolean hasTraining, UUID pushedBySessionId, boolean seriesStopped) {
}
