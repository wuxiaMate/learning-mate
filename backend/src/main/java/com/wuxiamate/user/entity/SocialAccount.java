package com.wuxiamate.user.entity;

import java.time.Instant;
import java.util.UUID;

import com.wuxiamate.auth.oauth.OAuthProvider;
import com.wuxiamate.global.entity.BaseTimeEntity;
import com.wuxiamate.global.persistence.UuidV7;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 사용자의 로그인 수단 (social_accounts)
 * - 사용자 식별: (provider, providerUserId)
 * - 소셜 계정 하나 = 계정 하나 (같은 사람이라도 Google·카카오는 서로 다른 계정)
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SocialAccount extends BaseTimeEntity {

	/** UUIDv7, 저장 전 앱에서 생성 */
	private UUID id;

	private UUID userId;

	private OAuthProvider provider;

	/** 제공자 발급 사용자 ID (카카오는 숫자 → 문자열 변환 저장) */
	private String providerUserId;

	/** 참고용 이메일, 없을 수 있음 (카카오는 이메일 동의 선택) */
	private String email;

	private Instant lastLoginAt;

	private SocialAccount(User user, OAuthProvider provider, String providerUserId, String email, Instant lastLoginAt) {
		super(lastLoginAt);
		this.id = UuidV7.next();
		this.userId = user.getId();
		this.provider = provider;
		this.providerUserId = providerUserId;
		this.email = email;
		this.lastLoginAt = lastLoginAt;
	}

	/** 가입 시 사용자와 소셜 계정 연결 (가입 = 첫 로그인 → lastLoginAt 함께 기록) */
	public static SocialAccount link(User user, OAuthProvider provider, String providerUserId, String email, Instant now) {
		return new SocialAccount(user, provider, providerUserId, email, now);
	}

	/** 재로그인 시 마지막 로그인 시각 갱신 */
	public void recordLogin(Instant now) {
		this.lastLoginAt = now;
	}
}
