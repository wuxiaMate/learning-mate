package com.wuxiamate.focus.dto.response;

import java.time.Instant;
import java.util.UUID;

import com.wuxiamate.focus.dto.FocusSession;
import com.wuxiamate.focus.enums.SessionKind;
import com.wuxiamate.focus.enums.SessionPlace;
import com.wuxiamate.focus.enums.SessionState;
import com.wuxiamate.focus.enums.SessionStatus;

public record StartFocusSessionResponse(
		UUID id,
		int roundNo,
		SessionKind kind,
		SessionStatus status,
		SessionState currentState,
		String title,
		Integer targetSeconds,
		SessionPlace placeCode,
		Instant startedAt,
		UUID planId) {

	public static StartFocusSessionResponse from(FocusSession session) {
		return new StartFocusSessionResponse(
				session.getId(), session.getRoundNo(), session.getKind(), session.getStatus(),
				session.getCurrentState(), session.getTitle(), session.getTargetSeconds(),
				session.getPlaceCode(), session.getStartedAt(), session.getPlanId());
	}
}
