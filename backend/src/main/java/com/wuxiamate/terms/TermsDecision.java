package com.wuxiamate.terms;

import java.io.Serializable;
import java.time.Instant;

/**
 * 약관 항목 하나에 대한 사용자의 결정
 * - 약관 동의 화면에서 만들어 가입 대기 세션에 보관, 가입 완료 시 동의 이력으로 저장
 * - decidedAt: 가입 완료 시각이 아닌 실제로 동의한 시각
 * - 세션은 DB에 직렬화 저장 → Serializable 필수
 */
public record TermsDecision(TermsType type, String version, boolean agreed, Instant decidedAt)
		implements Serializable {
}
