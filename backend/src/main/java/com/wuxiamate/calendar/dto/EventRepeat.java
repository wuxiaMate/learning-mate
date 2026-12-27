package com.wuxiamate.calendar.dto;

import java.time.LocalDate;
import java.util.List;

import com.wuxiamate.calendar.enums.EventRepeatType;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 반복 방식과 마지막 날짜, 요일(1=월 … 7=일)은 매주 반복에만 사용 */
public record EventRepeat(
		@NotNull EventRepeatType type,
		@Size(max = 7) List<@NotNull @Min(1) @Max(7) Integer> weekdays,
		@NotNull LocalDate endsOn) {
}
