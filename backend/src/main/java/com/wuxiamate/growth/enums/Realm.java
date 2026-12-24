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
	 * 2. 경지 시작 이후 쌓은 내공을 구간의 3등분 단위로 나눠 세부 단계 순번 계산
	 * 3. 순번을 0~2로 제한해 하수·중수·고수 반환 (구간을 넘긴 최종 경지는 고수)
	 */
	public RealmTier tier(long innerPower) {
		var next = ordinal() + 1;
		var realms = values();
		long span = next < realms.length ? realms[next].requiredInnerPower - requiredInnerPower : 40_000;
		var tiers = RealmTier.values();
		long position = Math.max(0, innerPower - requiredInnerPower) * tiers.length / span;
		return tiers[(int) Math.min(position, tiers.length - 1)];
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
