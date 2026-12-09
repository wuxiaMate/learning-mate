package com.wuxiamate.plan.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** 계획 저장에 필요한 ID, 반복상의 날짜 및 UTC 시간 구간 */
public record PlanWrite(
		UUID id, UUID seriesId, LocalDate occurrenceDate, PlanTemplate template,
		Instant startsAt, Instant endsAt) {
}
