package com.wuxiamate.growth.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

import com.wuxiamate.focus.enums.SessionKind;
import com.wuxiamate.growth.dto.SessionReward.Reason;
import com.wuxiamate.growth.enums.Realm;
import com.wuxiamate.growth.enums.SolarTerm;

/** 수련 결과값과 현재 성장 상태를 받아 내공·경지를 계산하는 규칙 */
final class SessionRewardPolicy {
	static final String RULE_VERSION = "v2";
	private static final BigDecimal STANDARD_MULTIPLIER = new BigDecimal("1.00");
	private static final BigDecimal GOAL_MULTIPLIER = new BigDecimal("1.20");
	private static final BigDecimal PENALTY_MULTIPLIER = new BigDecimal("0.50");
	private static final BigDecimal SOLAR_TERM_MULTIPLIER = new BigDecimal("1.50");
	private static final int MIN_FOCUS_RATE = 70;

	private SessionRewardPolicy() {
	}

	// ------------------------------------------------------------
	// 1. 보상 판정
	// ------------------------------------------------------------

	/** 1. 순공이 확정된 입력인지 확인
	 *  2. 운기는 목표가 없어야 하며, 폐관은 목표와 순공 1분 이상일 때의 집중률이 필요
	 */
	static boolean hasRequiredMetrics(SessionKind kind, Integer focusSeconds, Integer targetSeconds, Integer focusRate) {
		if (focusSeconds == null || focusSeconds < 0) {
			return false;
		}
		if (kind == SessionKind.BREATHING) {
			return targetSeconds == null;
		}
		return kind == SessionKind.SECLUSION && targetSeconds != null
				&& (focusSeconds < 60 || (focusRate != null && focusRate >= 0 && focusRate <= 100));
	}

	/** 1. 순공을 분 단위로 절사하고 1분 미만은 미지급 판정
	 *  2. 폐관 수련은 집중률 패널티, 목표 달성 보너스 순으로 배율 결정
	 *  3. 수련이 끝난 날이 절기면 결정한 배율에 1.5를 곱함 (term이 null이면 절기 아님)
	 *  4. 지급량의 소수점을 버리고 0이면 절사에 따른 미지급 판정
	 */
	static Decision calculate(SessionKind kind, int focusSeconds, Integer targetSeconds, Integer focusRate,
			SolarTerm term) {
		int minutes = focusSeconds / 60;
		if (minutes == 0) {
			return new Decision(0, 0, STANDARD_MULTIPLIER, false, false, null, STANDARD_MULTIPLIER, Reason.BELOW_MIN_FOCUS);
		}

		boolean goalReached = false;
		boolean penalized = false;
		BigDecimal multiplier = STANDARD_MULTIPLIER;
		if (kind == SessionKind.SECLUSION) {
			goalReached = focusSeconds >= targetSeconds;
			penalized = focusRate < MIN_FOCUS_RATE;
			if (penalized) {
				multiplier = PENALTY_MULTIPLIER;
			} else if (goalReached) {
				multiplier = GOAL_MULTIPLIER;
			}
		}
		BigDecimal eventMultiplier = term == null ? STANDARD_MULTIPLIER : SOLAR_TERM_MULTIPLIER;
		multiplier = multiplier.multiply(eventMultiplier).setScale(2, RoundingMode.UNNECESSARY);
		int amount = multiplier.multiply(BigDecimal.valueOf(minutes)).setScale(0, RoundingMode.DOWN).intValueExact();
		Reason reason = amount == 0 ? Reason.BELOW_MIN_REWARD : null;
		return new Decision(amount, minutes, multiplier, goalReached, penalized, term, eventMultiplier, reason);
	}

	/** 1. 폐기 수련은 순공 집계 없이 미지급 판정 */
	static Decision discarded() {
		return new Decision(0, 0, STANDARD_MULTIPLIER, false, false, null, STANDARD_MULTIPLIER, Reason.SESSION_DISCARDED);
	}

	/** 지급량과 판정 근거. multiplier는 절기 배율(eventMultiplier)까지 곱한 최종 배율 */
	record Decision(int amount, int baseMinutes, BigDecimal multiplier, boolean goalReached,
			boolean penalized, SolarTerm event, BigDecimal eventMultiplier, Reason reason) {
	}

	// ------------------------------------------------------------
	// 2. 성장 계산
	// ------------------------------------------------------------

	/** 1. 현재 내공에 지급량을 더하고 저장 범위 초과 시 ArithmeticException (재판정 차액은 음수 가능)
	 *  2. 내공이 바뀐 경우 도달한 경지를 계산하고 상승 여부를 반환, 내공이 줄어도 경지는 유지
	 */
	static Progress projectGrowth(long currentInnerPower, Realm currentRealm, int amount) {
		long innerPower = Math.addExact(currentInnerPower, amount);
		Realm realm = amount == 0 ? currentRealm : currentRealm.promote(innerPower);
		return new Progress(innerPower, realm, realm != currentRealm);
	}

	record Progress(long innerPower, Realm realm, boolean promoted) {
	}
}
