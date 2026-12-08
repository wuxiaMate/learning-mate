package com.wuxiamate.user.dto.request;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * 오늘 하루 순공 목표 저장 요청
 * - 소수점 이하를 포함하지 않는 60~1440분
 */
public record DailyGoalRequest(
		@NotNull @Min(60) @Max(1440) @Digits(integer = 4, fraction = 0) BigDecimal goalMinutes) {
}
