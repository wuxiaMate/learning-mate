package com.wuxiamate.auth.dto.request;

import jakarta.validation.constraints.NotBlank;

public record OAuthCallbackRequest(@NotBlank String code, String state) {

}
