package com.wuxiamate.growth.enums;

/**
 * 24절기 (solar_terms.term_code, session_rewards.event_code)
 * - 춘분(태양 황경 0도)부터 15도 간격 순서
 * - 값 이름은 DB CHECK 제약과 같음
 */
public enum SolarTerm {
	CHUNBUN("춘분"),
	CHEONGMYEONG("청명"),
	GOGU("곡우"),
	IPHA("입하"),
	SOMAN("소만"),
	MANGJONG("망종"),
	HAJI("하지"),
	SOSEO("소서"),
	DAESEO("대서"),
	IPCHU("입추"),
	CHEOSEO("처서"),
	BAEKRO("백로"),
	CHUBUN("추분"),
	HALLO("한로"),
	SANGGANG("상강"),
	IPDONG("입동"),
	SOSEOL("소설"),
	DAESEOL("대설"),
	DONGJI("동지"),
	SOHAN("소한"),
	DAEHAN("대한"),
	IPCHUN("입춘"),
	USU("우수"),
	GYEONGCHIP("경칩");

	private final String displayName;

	SolarTerm(String displayName) {
		this.displayName = displayName;
	}

	public String displayName() {
		return displayName;
	}

	/** 1. 한글 절기 이름과 같은 값 반환, 없으면 IllegalArgumentException */
	public static SolarTerm ofName(String name) {
		for (SolarTerm term : values()) {
			if (term.displayName.equals(name)) {
				return term;
			}
		}
		throw new IllegalArgumentException("알 수 없는 절기: " + name);
	}
}
