package com.wuxiamate.calendar.dto.request;

import static com.wuxiamate.global.validation.InputLimits.EVENT_TITLE_MAX;

import java.time.LocalDate;
import java.time.LocalTime;

import com.wuxiamate.calendar.dto.EventRepeat;
import com.wuxiamate.calendar.enums.EventColor;
import com.wuxiamate.global.validation.TextLength;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/** 일정 입력, 종일 일정은 시각 없이 마지막 날까지 포함, 수정할 때만 조회한 버전 전달 */
public record EventSaveRequest(
		@NotBlank @TextLength(min = 1, max = EVENT_TITLE_MAX) String title,
		@NotNull EventColor colorKey,
		@NotNull Boolean allDay,
		@NotNull LocalDate startDate,
		LocalTime startTime,
		@NotNull LocalDate endDate,
		LocalTime endTime,
		@NotNull Boolean alarm,
		@Valid EventRepeat repeat,
		@PositiveOrZero Integer version) {
}
