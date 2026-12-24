package com.wuxiamate.terms.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.wuxiamate.global.response.ApiResponse;
import com.wuxiamate.terms.TermsCatalog;
import com.wuxiamate.terms.dto.response.PolicyResponse;
import com.wuxiamate.terms.dto.response.TermsItemResponse;

import lombok.RequiredArgsConstructor;

/**
 * 약관·개인정보 처리방침 조회
 * - 로그인 없이 조회 가능 (가입 전 확인, 누구나 볼 수 있게 게시)
 */
@RestController
@RequestMapping("/api/terms")
@RequiredArgsConstructor
public class TermsController {

	private final TermsCatalog termsCatalog;

	// 가입 시 동의받는 항목 목록 (본문 포함)
	@GetMapping
	public ResponseEntity<ApiResponse<List<TermsItemResponse>>> items() {
		List<TermsItemResponse> items = termsCatalog.items().stream().map(TermsItemResponse::of).toList();
		return ResponseEntity.ok(ApiResponse.ok(items));
	}

	// 개인정보 처리방침
	@GetMapping("/privacy-policy")
	public ResponseEntity<ApiResponse<PolicyResponse>> privacyPolicy() {
		return ResponseEntity.ok(ApiResponse.ok(PolicyResponse.of(termsCatalog.privacyPolicy())));
	}
}
