package com.wuxiamate.auth.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.wuxiamate.user.dto.response.UserResponse;

// status에 따라 로그인한 사용자 정보 또는 가입 화면의 추천 무호를 담는다. 값이 null인 필드는 JSON에서 생략한다.
public record OAuthCallbackResponse(
		Status status,
		@JsonInclude(JsonInclude.Include.NON_NULL) UserResponse user,
		@JsonInclude(JsonInclude.Include.NON_NULL) String suggestedNickname) {
	public enum Status {
		LOGGED_IN, SIGNUP_REQUIRED
	}

	public static OAuthCallbackResponse loggedIn(UserResponse user) {
        return new OAuthCallbackResponse(Status.LOGGED_IN, user, null);
    }

	public static OAuthCallbackResponse signupRequired(String nickname) {
        return new OAuthCallbackResponse(
                Status.SIGNUP_REQUIRED, null, nickname == null ? "" : nickname);
    }
}
