package com.wuxiamate.calendar.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.wuxiamate.calendar.enums.EventColor;

/** 저장할 일정 한 건 */
public record CalendarEventWrite(
		UUID id, UUID seriesId, LocalDate occurrenceDate, String title, EventColor colorKey,
		boolean allDay, Instant startsAt, Instant endsAt, boolean alarm) {
}
