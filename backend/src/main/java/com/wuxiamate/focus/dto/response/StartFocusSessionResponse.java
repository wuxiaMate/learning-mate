package com.wuxiamate.focus.dto.response;

import java.time.Instant;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.wuxiamate.focus.dto.FocusSession;
import com.wuxiamate.focus.enums.SessionKind;
import com.wuxiamate.focus.enums.SessionPlace;
import com.wuxiamate.focus.enums.SessionState;
import com.wuxiamate.focus.enums.SessionStatus;
import com.wuxiamate.focus.service.FocusSessionService.ActiveResult;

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
		UUID planId,
		UUID subjectId,
		UUID examId,
		Instant lastSeenAt,
		@JsonInclude(JsonInclude.Include.NON_NULL) Integer focusSecondsSoFar,
		@JsonInclude(JsonInclude.Include.NON_NULL) Integer unfocusedSecondsSoFar) {

	public static StartFocusSessionResponse from(FocusSession session) {
		return from(session, null, null);
	}

	public static StartFocusSessionResponse fromActive(ActiveResult result) {
		return from(result.session(), result.focusSecondsSoFar(), result.unfocusedSecondsSoFar());
	}

	private static StartFocusSessionResponse from(FocusSession session, Integer focusSecondsSoFar,
			Integer unfocusedSecondsSoFar) {
		return new StartFocusSessionResponse(
				session.getId(), session.getRoundNo(), session.getKind(), session.getStatus(),
				session.getCurrentState(), session.getTitle(), session.getTargetSeconds(),
				session.getPlaceCode(), session.getStartedAt(), session.getPlanId(), session.getSubjectId(), session.getExamId(),
				session.getLastSeenAt(), focusSecondsSoFar, unfocusedSecondsSoFar);
	}
}
