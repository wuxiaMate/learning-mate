package com.wuxiamate.auth.dto.request;

import java.util.List;

import com.wuxiamate.terms.TermsType;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

// 약관 동의 화면의 항목별 결정
// - 항목 빠짐·중복, 버전, 필수 동의 여부는 서비스(TermsCatalog)에서 검사
public record SignupTermsRequest(@NotEmpty List<@NotNull @Valid Agreement> agreements) {

	// version: 화면이 받은 약관 버전 그대로 전송 (본 내용과 저장되는 버전 일치 확인용)
	public record Agreement(@NotNull TermsType type, @NotNull String version, @NotNull Boolean agreed) {
	}
}
