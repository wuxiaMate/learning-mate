package com.wuxiamate.growth.dto;

import java.time.Instant;
import java.util.UUID;

import com.wuxiamate.growth.enums.Realm;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 사용자 내공 잔액·경지 (user_growth, 사용자와 1:1)
 * - PK = user_id, 가입할 때 함께 생성
 * - 내공은 내공 원장 합계의 캐시 (불일치 시 원장 기준)
 * - appearance: 회원이 고른 인물 외형, null이면 현재 경지의 외형 사용
 * - version: 출관 두 건이 동시에 내공을 더해도 값이 꼬이지 않게 하는 낙관적 잠금 (0부터 시작)
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserGrowth {

	private UUID userId;

	private long innerPower;

	private Realm realm;

	private Realm appearance;

	private int version;

	private Instant updatedAt;

	private UserGrowth(UUID userId, Instant now) {
		this.updatedAt = now;
		this.userId = userId;
		this.innerPower = 0;
		this.realm = Realm.SAMRYU;
	}

	/** 가입 시 성장 정보: 내공 0, 경지 삼류 */
	public static UserGrowth start(UUID userId, Instant now) {
		return new UserGrowth(userId, now);
	}
}
