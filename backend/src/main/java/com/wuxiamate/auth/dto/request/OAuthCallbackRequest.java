package com.wuxiamate.auth.dto.request;

import jakarta.validation.constraints.NotBlank;

// code는 공백만 있는 값도 거부하고, state는 AuthService에서 세션에 저장된 값과 대조한다.
public record OAuthCallbackRequest(@NotBlank String code, String state) {

}
