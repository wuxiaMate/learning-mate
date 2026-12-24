package com.wuxiamate.auth.dto.request;

import jakarta.validation.constraints.NotBlank;

// code: 공백만 있는 값 거부 / state: AuthService에서 세션 값과 대조
public record OAuthCallbackRequest(@NotBlank String code, String state) {

}
