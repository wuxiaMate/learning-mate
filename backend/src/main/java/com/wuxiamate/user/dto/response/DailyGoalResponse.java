package com.wuxiamate.user.dto.response;

import java.time.LocalDate;

/**
 * 하루 순공 목표 이력 한 건
 * - 한국 날짜 기준 적용 시작일과 목표 시간(분)
 */
public record DailyGoalResponse(LocalDate effectiveFrom, short goalMinutes) {
}
