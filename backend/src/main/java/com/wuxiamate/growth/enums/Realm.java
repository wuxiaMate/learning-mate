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
