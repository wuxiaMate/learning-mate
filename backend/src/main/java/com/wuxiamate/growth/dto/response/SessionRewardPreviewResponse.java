package com.wuxiamate.growth.dto.response;

import java.math.BigDecimal;

import com.wuxiamate.growth.dto.SessionReward.Reason;
import com.wuxiamate.growth.enums.Realm;

/** 입력값 기준 예상 내공 및 경지 변화 */
public record SessionRewardPreviewResponse(
		String ruleVersion,
		int amount,
		int baseMinutes,
		BigDecimal multiplier,
		boolean goalReached,
		boolean penalized,
		SessionRewardResponse.Event event,
		Reason reasonCode,
		long projectedInnerPower,
		Realm projectedRealm,
		String projectedRealmName,
		boolean promoted
) {
}
