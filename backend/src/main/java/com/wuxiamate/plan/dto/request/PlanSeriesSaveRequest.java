package com.wuxiamate.plan.dto.request;

import java.time.LocalDate;
import java.util.List;

import com.wuxiamate.plan.enums.PlanRepeatType;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/** 반복 계획 규칙과 기간, 수정 시 필요한 조회 버전 */
public record PlanSeriesSaveRequest(
		LocalDate startsOn,
		@NotNull LocalDate endsOn,
		@NotNull PlanRepeatType repeatType,
		@Size(max = 7) List<@NotNull @Min(1) @Max(7) Integer> weekdays,
		@NotNull @Valid PlanDetailsRequest details,
		@PositiveOrZero Integer version) {
}
