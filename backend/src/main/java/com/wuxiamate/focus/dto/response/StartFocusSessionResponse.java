package com.wuxiamate.focus.dto.response;

import java.time.Instant;

import com.wuxiamate.focus.entity.FocusSession;
import com.wuxiamate.focus.enums.SessionMode;
import com.wuxiamate.focus.enums.SessionState;
import com.wuxiamate.focus.enums.SessionStatus;

public record StartFocusSessionResponse(
		long id,
		SessionStatus status,
		SessionMode mode,
		SessionState currentState,
		String goal,
		Instant stasrtedAt
) {
	public static StartFocusSessionResponse from(FocusSession session) {
		return new StartFocusSessionResponse(
                session.getId(),
                session.getStatus(),
                session.getMode(),
                session.getCurrentState(),
                session.getGoal(),
                session.getStartedAt()
        );				
	}
}
