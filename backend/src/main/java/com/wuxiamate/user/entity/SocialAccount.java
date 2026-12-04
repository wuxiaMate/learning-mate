package com.wuxiamate.user.entity;

import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.UuidGenerator;

import com.wuxiamate.auth.oauth.OAuthProvider;
import com.wuxiamate.global.entity.BaseTimeEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 사용자의 로그인 수단 (social_accounts)
 * - 사용자 식별: (provider, providerUserId)
 * - 소셜 계정 하나 = 계정 하나 (같은 사람이라도 Google·카카오는 서로 다른 계정)
 */
@Entity
@Table(
	name = "social_accounts",
	uniqueConstraints = {
		// 같은 소셜 계정으로 계정 중복 생성 불가
		@UniqueConstraint(name = "uk_social_accounts_provider_user", columnNames = {"provider", "provider_user_id"}),
		// 사용자당 로그인 수단 1개 (계정 연결 기능 없음)
		@UniqueConstraint(name = "uk_social_accounts_user", columnNames = {"user_id"})
	}
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SocialAccount extends BaseTimeEntity {

	/** UUIDv7, 저장 전 앱에서 생성 */
	@Id
	@UuidGenerator(style = UuidGenerator.Style.VERSION_7)
	private UUID id;

	/**
	 * 소셜 계정의 사용자 (LAZY: 소셜 계정 조회 시 users 즉시 조회 안 함)
	 * - 1:1이지만 @OneToOne 대신 @ManyToOne + uk_social_accounts_user 사용
	 * - 이유: @OneToOne은 이름 없는 UNIQUE를 추가로 만들어 제약 중복 발생
	 */
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false)
	private User user;

	@Enumerated(EnumType.STRING) // 순번(0,1,2) 대신 이름(KAKAO) 저장, enum 순서 변경에 안전
	@Column(nullable = false, length = 20)
	private OAuthProvider provider;

	/** 제공자 발급 사용자 ID (카카오는 숫자 → 문자열 변환 저장) */
	@Column(name = "provider_user_id", nullable = false, length = 100)
	private String providerUserId;

	/** 참고용 이메일, 없을 수 있음 (카카오는 이메일 동의 선택) */
	@Column(length = 255)
	private String email;

	@Column(name = "last_login_at", nullable = false)
	private Instant lastLoginAt;

	private SocialAccount(User user, OAuthProvider provider, String providerUserId, String email, Instant lastLoginAt) {
		this.user = user;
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
