package com.wuxiamate.terms.dto.response;

import com.wuxiamate.terms.TermsCatalog;

// 공개 문서 (개인정보 처리방침)
public record PolicyResponse(String title, String version, String content) {
	public static PolicyResponse of(TermsCatalog.Policy policy) {
		return new PolicyResponse(policy.title(), policy.version(), policy.content());
	}
}
