package com.wuxiamate.focus.dto.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record TrainingRecord(UUID id, int roundNo, String title, String kind, UUID subjectId,
		String subjectName, UUID examId, String examName, Instant startedAt, Instant endedAt,
		Integer targetSeconds, int focusSeconds, Integer focusRate, int awaySeconds, int unknownSeconds,
		int pausedSeconds, String endReason, Integer reward, Boolean penalized, String note) {

	public record Segment(String state, Instant startedAt, Instant endedAt, int seconds) {
	}

	public record Event(String type, String reason, Instant occurredAt) {
	}

	public record Detail(TrainingRecord record, List<Segment> segments, List<Event> events) {
	}

	public record Dates(List<Day> days, long totalDays, int page, int size) {
	}

	public record Day(LocalDate date, int sessionCount, long focusSeconds) {
	}
}
