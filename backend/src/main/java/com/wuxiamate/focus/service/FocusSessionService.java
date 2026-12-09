package com.wuxiamate.focus.service;

import java.util.UUID;

import com.wuxiamate.focus.dto.request.StartFocusSessionRequest;
import com.wuxiamate.focus.entity.FocusSession;

public interface FocusSessionService {

	record StartResult(FocusSession session, boolean created) {
	}

	StartResult start(UUID userId, StartFocusSessionRequest request);
}
