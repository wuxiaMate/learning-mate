package com.wuxiamate.growth.dto.response;

import java.math.BigDecimal;
import java.util.UUID;

import com.wuxiamate.growth.dto.SessionReward;
import com.wuxiamate.growth.enums.Realm;

/** 출관 결과에 표시하는 내공·배율·경지 상승 정보 */
public record SessionRewardResponse(
		UUID sessionId,
		SessionReward.Status status,
		int amount,
		int baseMinutes,
		BigDecimal multiplier,
		boolean goalReached,
		boolean penalized,
		SessionReward.Reason reasonCode,
		Promotion promotion
) {
	/** 1. 저장된 판정을 응답으로 변환
	 *  2. 이 수련으로 경지가 상승한 경우에만 경지 코드와 이름 구성
	 */
	public static SessionRewardResponse from(SessionReward reward) {
		Realm realm = reward.promotedToRealm();
		Promotion promotion = realm == null ? null : new Promotion(realm, realm.displayName());
		return new SessionRewardResponse(reward.sessionId(), reward.status(), reward.amount(), reward.baseMinutes(),
				reward.multiplier(), reward.goalReached(), reward.penalized(), reward.reasonCode(), promotion);
	}

	public record Promotion(Realm realm, String realmName) {
	}
}
