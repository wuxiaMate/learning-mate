package com.wuxiamate.auth.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.wuxiamate.user.dto.response.UserResponse;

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
