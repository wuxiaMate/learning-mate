package com.wuxiamate.user.controller;

import java.util.UUID;

import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.wuxiamate.auth.dto.request.NicknameCheckRequest;
import com.wuxiamate.auth.dto.response.NicknameCheckResponse;
import com.wuxiamate.global.annotation.LoginUser;
import com.wuxiamate.global.response.ApiResponse;
import com.wuxiamate.user.dto.response.UserResponse;
import com.wuxiamate.user.service.UserService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * 로그인 사용자 설정 API
 * - 로그인 세션의 사용자 ID를 기준으로 무호 중복 확인 및 변경
 * - 응답 캐시 금지
 */
@RestController
@RequestMapping("/api/users/me")
@RequiredArgsConstructor
public class UserController {

	private final UserService userService;

	// ------------------------------------------------------------
	// 1. 무호 확인 및 변경
	// ------------------------------------------------------------

	/**
	 * POST /nickname-check: 새 무호 사용 가능 여부 조회
	 * 1. 로그인 세션에서 사용자 ID 주입 (세션 없으면 401 UNAUTHENTICATED)
	 * 2. 요청 무호의 앞뒤 공백 제거 후 2~12자 검증 (실패 시 400 VALIDATION_FAILED)
	 * 3. 본인을 제외하고 대소문자를 무시해 중복 조회
	 * 4. 200 응답의 available에 사용 가능 여부 반환
	 */
	@PostMapping(path = "/nickname-check", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<ApiResponse<NicknameCheckResponse>> checkNickname(
			@LoginUser UUID userId,
			@Valid @RequestBody NicknameCheckRequest body) {
		boolean available = userService.isNicknameAvailableForUser(userId, body.nickname());

		return ResponseEntity.ok()
				.cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(new NicknameCheckResponse(available)));
	}

	/**
	 * PATCH /nickname: 로그인 사용자의 무호 변경
	 * 1. 로그인 세션에서 사용자 ID 주입 (세션 없으면 401 UNAUTHENTICATED)
	 * 2. 요청 무호의 앞뒤 공백 제거 후 2~12자 검증 (실패 시 400 VALIDATION_FAILED)
	 * 3. 사용자 ID와 무호를 서비스로 전달 (사용자 없음 404 USER_NOT_FOUND, 무호 중복 409 NICKNAME_TAKEN)
	 * 4. 200 응답에 변경된 사용자 정보 반환
	 */
	@PatchMapping(path = "/nickname", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<ApiResponse<UserResponse>> changeNickname(
			@LoginUser UUID userId,
			@Valid @RequestBody NicknameCheckRequest body) {
		UserResponse user = userService.changeNickname(userId, body.nickname());

		return ResponseEntity.ok()
				.cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(user));
	}
}
