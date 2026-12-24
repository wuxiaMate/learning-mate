package com.wuxiamate.terms.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.wuxiamate.terms.TermsCatalog;
import com.wuxiamate.terms.TermsType;

// 약관 동의 화면의 항목 하나
// - version: 동의 요청에 그대로 돌려보냄
// - summary: 요약이 없는 항목은 JSON에서 생략
public record TermsItemResponse(
		TermsType type,
		String title,
		boolean required,
		String version,
		@JsonInclude(JsonInclude.Include.NON_NULL) String summary,
		String content) {
	public static TermsItemResponse of(TermsCatalog.Item item) {
		return new TermsItemResponse(
				item.type(), item.title(), item.required(), item.version(), item.summary(), item.content());
	}
}
