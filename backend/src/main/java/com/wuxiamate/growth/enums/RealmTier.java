package com.wuxiamate.growth.enums;

/**
 * 경지 안 세부 단계
 * - 경지 구간을 3등분해 낮은 순서대로 하수·중수·고수로 구분
 */
public enum RealmTier {
	HASU("하수"),
	JUNGSU("중수"),
	GOSU("고수");

	private final String displayName;

	RealmTier(String displayName) {
		this.displayName = displayName;
	}

	public String displayName() {
		return displayName;
	}
}
