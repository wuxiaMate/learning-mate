package com.wuxiamate.growth.enums;

/**
 * 경지 (user_growth.realm_code)
 * - 낮은 경지부터 순서대로, 가입 시 SAMRYU(삼류)로 시작
 * - 값 이름은 DB CHECK 제약과 같음
 */
public enum Realm {
	SAMRYU, IRYU, ILRYU, JEOLJEONG, CHOJEOLJEONG, HWAGYEONG, HYEONGYEONG, SAENGSAGYEONG
}
