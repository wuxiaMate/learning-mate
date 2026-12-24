package com.wuxiamate.terms;

/**
 * 가입 시 동의받는 항목 (user_terms_agreements.terms_type)
 * - required: 동의해야 가입 가능한 항목
 * - 선택 항목은 동의하지 않아도 가입 가능, 거부도 기록
 */
public enum TermsType {
	/** 서비스 이용약관 */
	SERVICE(true),
	/** 개인정보 수집·이용 */
	PRIVACY(true),
	/** 만 14세 이상 확인 (만 14세 미만은 법정대리인 동의 필요 → 가입 불가) */
	AGE_14(true),
	/** 마케팅 정보 수신 (광고성 정보 전송 사전 동의) */
	MARKETING(false);

	private final boolean required;

	TermsType(boolean required) {
		this.required = required;
	}

	public boolean required() {
		return required;
	}
}
