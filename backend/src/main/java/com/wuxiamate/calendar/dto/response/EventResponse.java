package com.wuxiamate.calendar.dto.response;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

import com.wuxiamate.calendar.dto.EventRepeat;
import com.wuxiamate.calendar.enums.EventColor;

/** 한국 날짜와 시각으로 표시한 일정, 종일 일정은 시각이 null이고 종료일은 마지막 날 */
public record EventResponse(
		UUID id, String title, EventColor colorKey, boolean allDay,
		LocalDate startDate, LocalTime startTime, LocalDate endDate, LocalTime endTime,
		boolean alarm, EventRepeat repeat, int version) {
}
