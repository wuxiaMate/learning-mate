package com.wuxiamate.focus.dto.response;

import java.time.Instant;
import java.util.UUID;

import com.wuxiamate.focus.dto.FocusSession;

public record AutoEndedFocusSessionResponse(
		UUID id,
		String title,
		int roundNo,
		Integer targetSeconds,
		int focusSeconds,
		Instant startedAt,
		Instant endedAt,
		String endReason) {

	public static AutoEndedFocusSessionResponse from(FocusSession session) {
		return new AutoEndedFocusSessionResponse(session.getId(), session.getTitle(), session.getRoundNo(),
				session.getTargetSeconds(), session.getFocusSeconds(), session.getStartedAt(), session.getEndedAt(),
				session.getEndReason());
	}
}
