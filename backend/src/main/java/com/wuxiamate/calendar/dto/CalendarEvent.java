package com.wuxiamate.calendar.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import com.wuxiamate.calendar.enums.EventColor;
import com.wuxiamate.calendar.enums.EventRepeatType;

/** 저장된 일정 한 건과 속한 반복 규칙 */
public record CalendarEvent(
		UUID id, UUID seriesId, LocalDate occurrenceDate, boolean detached, String title, EventColor colorKey,
		boolean allDay, Instant startsAt, Instant endsAt, boolean alarm, int version,
		EventRepeatType repeatType, String weekdaysJson, LocalDate repeatEndsOn) {

	/**
	 * 반복 규칙 변환
	 * 1. 반복에 속하지 않은 일정은 null
	 * 2. 저장된 요일 배열을 숫자 목록으로 변환, 매주 반복이 아니면 빈 목록
	 */
	public EventRepeat repeat() {
		if (seriesId == null) return null;
		List<Integer> weekdays = weekdaysJson == null ? List.of()
				: Arrays.stream(weekdaysJson.substring(1, weekdaysJson.length() - 1).split(","))
						.map(String::strip)
						.map(Integer::valueOf)
						.toList();
		return new EventRepeat(repeatType, weekdays, repeatEndsOn);
	}
}
