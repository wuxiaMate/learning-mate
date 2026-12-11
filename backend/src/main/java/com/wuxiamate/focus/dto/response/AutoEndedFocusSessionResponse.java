package com.wuxiamate.focus.dto.response;

import java.time.Instant;
import java.util.UUID;

import com.wuxiamate.focus.dto.FocusSession;
import com.wuxiamate.focus.enums.SessionStatus;
import com.wuxiamate.growth.dto.response.SessionRewardResponse;

public record AutoEndedFocusSessionResponse(
		UUID id,
		String title,
		int roundNo,
		Integer targetSeconds,
		int focusSeconds,
		Instant startedAt,
		Instant endedAt,
		String endReason,
		SessionStatus status,
		Integer awaySeconds,
		Integer unknownSeconds,
		int pushedPlanCount,
		SessionRewardResponse reward) {

	public static AutoEndedFocusSessionResponse from(FocusSession session, SessionRewardResponse reward) {
		return new AutoEndedFocusSessionResponse(session.getId(), session.getTitle(), session.getRoundNo(),
				session.getTargetSeconds(), session.getFocusSeconds(), session.getStartedAt(), session.getEndedAt(),
				session.getEndReason(), session.getStatus(), session.getAwaySeconds(),
				session.getUnknownSeconds(), session.getPushedPlanCount(), reward);
	}
}
