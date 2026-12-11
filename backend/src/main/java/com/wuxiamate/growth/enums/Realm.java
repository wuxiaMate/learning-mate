package com.wuxiamate.growth.enums;

/**
 * 경지 (user_growth.realm_code)
 * - 낮은 경지부터 순서대로, 가입 시 SAMRYU(삼류)로 시작
 * - 값 이름은 DB CHECK 제약과 같음
 */
public enum Realm {
	SAMRYU("삼류", 0),
	IRYU("이류", 1_000),
	ILRYU("일류", 3_000),
	JEOLJEONG("절정", 8_000),
	CHOJEOLJEONG("초절정", 15_000),
	HWAGYEONG("화경", 30_000),
	HYEONGYEONG("현경", 50_000),
	SAENGSAGYEONG("생사경", 80_000);

	private final String displayName;
	private final long requiredInnerPower;

	Realm(String displayName, long requiredInnerPower) {
		this.displayName = displayName;
		this.requiredInnerPower = requiredInnerPower;
	}

	public String displayName() {
		return displayName;
	}

	/**
	 * 1. 현재 경지와 다음 경지의 내공 차이를 구간으로 계산, 최종 경지는 40,000 사용
	 * 2. 구간의 90·60·30% 경계를 높은 순서로 검사하고 충족한 세부 단계 반환
	 * 3. 세부 단계에 도달하지 못하면 현재 경지의 정수 단계 반환
	 */
	public String stageLabel(long innerPower) {
		var next = ordinal() + 1;
		var realms = values();
		long span = next < realms.length ? realms[next].requiredInnerPower - requiredInnerPower : 40_000;
		for (int tenth = 9; tenth >= 3; tenth -= 3) {
			if (innerPower >= requiredInnerPower + span * tenth / 10) {
				return next + "." + tenth;
			}
		}
		return Integer.toString(next);
	}

	/** 1. 누적 내공으로 도달한 상위 경지 중 가장 높은 경지를 반환
	 *  2. 도달한 상위 경지가 없으면 현재 경지를 유지
	 */
	public Realm promote(long innerPower) {
		Realm[] realms = values();
		for (int i = realms.length - 1; i > ordinal(); i--) {
			if (innerPower >= realms[i].requiredInnerPower) {
				return realms[i];
			}
		}
		return this;
	}
}
