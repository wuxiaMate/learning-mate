package com.wuxiamate.user.entity;

import java.time.Instant;
import java.util.UUID;

import com.wuxiamate.terms.TermsDecision;
import com.wuxiamate.terms.TermsType;
import com.wuxiamate.global.persistence.UuidV7;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 약관 동의 이력 (user_terms_agreements)
 * - 추가만 함: 동의·철회·재동의마다 새 행, 지난 행은 수정·삭제 안 함
 * - 현재 상태 = 사용자·종류별 decidedAt 가장 늦은 행
 * - 필수 약관은 동의 행만 존재 (DB CHECK), 거부·철회 행은 마케팅만
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserTermsAgreement {

	/** UUIDv7, 저장 전 앱에서 생성 */
	private UUID id;

	private UUID userId;

	private TermsType termsType;

	/** 동의한 약관 버전 (시행일 문자열) */
	private String termsVersion;

	/** 동의 true, 거부·철회 false */
	private boolean agreed;

	/** 사용자가 동의·거부를 결정한 시각 */
	private Instant decidedAt;

	private UserTermsAgreement(User user, TermsType termsType, String termsVersion, boolean agreed, Instant decidedAt) {
		this.id = UuidV7.next();
		this.userId = user.getId();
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
