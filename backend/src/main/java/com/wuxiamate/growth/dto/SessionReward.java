package com.wuxiamate.growth.dto;

import java.math.BigDecimal;
import java.util.UUID;

import com.wuxiamate.growth.enums.Realm;

/** 수련 한 회차의 보상 판정과 지급 당시 상승한 경지 */
public record SessionReward(
		UUID id,
		UUID sessionId,
		UUID userId,
		Status status,
		int amount,
		int baseMinutes,
		BigDecimal multiplier,
		boolean goalReached,
		boolean penalized,
		Reason reasonCode,
		Realm promotedToRealm
) {
	public enum Status {
		GRANTED, NOT_ELIGIBLE
	}

	public enum Reason {
		BELOW_MIN_FOCUS, BELOW_MIN_REWARD, SESSION_DISCARDED
	}
}
