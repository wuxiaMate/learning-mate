package com.wuxiamate.calendar.service;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.wuxiamate.calendar.dto.request.EventSaveRequest;
import com.wuxiamate.calendar.dto.response.EventResponse;
import com.wuxiamate.calendar.enums.EventScope;

/** 수련록 달력의 일정 관리 */
public interface CalendarEventService {

	List<EventResponse> list(UUID userId, LocalDate from, LocalDate to);

	EventResponse create(UUID userId, EventSaveRequest body);

	EventResponse update(UUID userId, UUID id, EventScope scope, EventSaveRequest body);

	void delete(UUID userId, UUID id, EventScope scope, int version);
}
