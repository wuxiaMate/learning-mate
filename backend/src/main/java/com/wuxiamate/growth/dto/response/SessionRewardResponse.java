package com.wuxiamate.growth.dto.response;

import java.math.BigDecimal;
import java.util.UUID;

import com.wuxiamate.growth.dto.SessionReward;
import com.wuxiamate.growth.enums.Realm;
import com.wuxiamate.growth.enums.SolarTerm;

/** 출관 결과에 표시하는 내공·배율·경지 상승 정보 */
public record SessionRewardResponse(
		UUID sessionId,
		SessionReward.Status status,
		int amount,
		int baseMinutes,
		BigDecimal multiplier,
		boolean goalReached,
		boolean penalized,
		Event event,
		SessionReward.Reason reasonCode,
		Promotion promotion
) {
	/** 1. 저장된 판정을 응답으로 변환
	 *  2. 절기 배율이 붙은 경우에만 절기 코드·이름·배율 구성
	 *  3. 이 수련으로 경지가 상승한 경우에만 경지 코드와 이름 구성
	 */
	public static SessionRewardResponse from(SessionReward reward) {
		Realm realm = reward.promotedToRealm();
		Promotion promotion = realm == null ? null : new Promotion(realm, realm.displayName());
		return new SessionRewardResponse(reward.sessionId(), reward.status(), reward.amount(), reward.baseMinutes(),
				reward.multiplier(), reward.goalReached(), reward.penalized(),
				Event.of(reward.eventCode(), reward.eventMultiplier()), reward.reasonCode(), promotion);
	}

	/** 절기 보너스. 배율은 multiplier에 이미 곱한 값 */
	public record Event(SolarTerm code, String name, BigDecimal multiplier) {
		/** 1. 절기 코드가 없으면 null, 있으면 화면에 표시할 이름 포함 */
		public static Event of(SolarTerm code, BigDecimal multiplier) {
			return code == null ? null : new Event(code, code.displayName(), multiplier);
		}
	}

	public record Promotion(Realm realm, String realmName) {
	}
}
