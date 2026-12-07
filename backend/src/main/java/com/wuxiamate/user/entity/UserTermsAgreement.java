package com.wuxiamate.user.entity;

import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.UuidGenerator;

import com.wuxiamate.terms.TermsDecision;
import com.wuxiamate.terms.TermsType;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 약관 동의 이력 (user_terms_agreements)
 * - 추가만 함: 동의·철회·재동의마다 새 행, 지난 행은 수정·삭제 안 함
 * - 현재 상태 = 사용자·종류별 decidedAt 가장 늦은 행
 * - 필수 약관은 동의 행만 존재 (DB CHECK), 거부·철회 행은 마케팅만
 */
@Entity
@Table(name = "user_terms_agreements")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserTermsAgreement {

	/** UUIDv7, 저장 전 앱에서 생성 */
	@Id
	@UuidGenerator(style = UuidGenerator.Style.VERSION_7)
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false)
	private User user;

	@Enumerated(EnumType.STRING)
	@Column(name = "terms_type", nullable = false, length = 20)
	private TermsType termsType;

	/** 동의한 약관 버전 (시행일 문자열) */
	@Column(name = "terms_version", nullable = false, length = 20)
	private String termsVersion;

	/** 동의 true, 거부·철회 false */
	@Column(nullable = false)
	private boolean agreed;

	/** 사용자가 동의·거부를 결정한 시각 */
	@Column(name = "decided_at", nullable = false, updatable = false)
	private Instant decidedAt;

	private UserTermsAgreement(User user, TermsType termsType, String termsVersion, boolean agreed, Instant decidedAt) {
		this.user = user;
		this.termsType = termsType;
		this.termsVersion = termsVersion;
		this.agreed = agreed;
		this.decidedAt = decidedAt;
	}

	/** 약관 결정 하나 → 이력 행 하나 */
	public static UserTermsAgreement record(User user, TermsDecision decision) {
		return new UserTermsAgreement(user, decision.type(), decision.version(), decision.agreed(), decision.decidedAt());
	}
}
