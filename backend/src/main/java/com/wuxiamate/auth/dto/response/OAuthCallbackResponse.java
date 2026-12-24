package com.wuxiamate.auth.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.wuxiamate.user.dto.response.UserResponse;

/**
 * 소셜 로그인 콜백 결과 (null 필드는 JSON에서 생략)
 * - LOGGED_IN: user = 로그인한 사용자
 * - SIGNUP_REQUIRED: suggestedNickname = 제공자 이름 (가입 무호 기본값, 없으면 빈 문자열)
 * - RECOVERY_AVAILABLE: 탈퇴 신청 후 30일 이내 계정, 내용 없음 (복구 화면이 GET /recovery로 조회)
 */
public record OAuthCallbackResponse(
		Status status,
		@JsonInclude(JsonInclude.Include.NON_NULL) UserResponse user,
		@JsonInclude(JsonInclude.Include.NON_NULL) String suggestedNickname) {

	public enum Status {
		LOGGED_IN, SIGNUP_REQUIRED, RECOVERY_AVAILABLE, WITHDRAWN
	}

	public static OAuthCallbackResponse loggedIn(UserResponse user) {
		return new OAuthCallbackResponse(Status.LOGGED_IN, user, null);
	}

	public static OAuthCallbackResponse signupRequired(String nickname) {
		return new OAuthCallbackResponse(Status.SIGNUP_REQUIRED, null, nickname == null ? "" : nickname);
	}

	public static OAuthCallbackResponse recoveryAvailable() {
		return new OAuthCallbackResponse(Status.RECOVERY_AVAILABLE, null, null);
	}
}
