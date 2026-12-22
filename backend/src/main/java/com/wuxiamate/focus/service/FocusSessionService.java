package com.wuxiamate.focus.service;

import java.util.Optional;
import java.util.UUID;

import com.wuxiamate.focus.dto.request.StartFocusSessionRequest;
import com.wuxiamate.focus.dto.FocusSession;

public interface FocusSessionService {

	record StartResult(FocusSession session, boolean created) {
	}

	record ActiveResult(FocusSession session, int focusSecondsSoFar, int unfocusedSecondsSoFar) {
	}

	Optional<ActiveResult> active(UUID userId, UUID clientDeviceId);

	FocusSession autoEnded(UUID userId, UUID sessionId);

	StartResult start(UUID userId, StartFocusSessionRequest request);
}
