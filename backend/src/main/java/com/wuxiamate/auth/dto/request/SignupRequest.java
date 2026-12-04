package com.wuxiamate.auth.dto.request;

import static com.wuxiamate.global.validation.InputLimits.NICKNAME_MAX;
import static com.wuxiamate.global.validation.InputLimits.NICKNAME_MIN;

import com.wuxiamate.global.validation.TextLength;

import jakarta.validation.constraints.NotNull;

// 가입 화면의 무호 입력 (소셜 계정 정보는 세션에서 조회)
// - 앞뒤 공백은 JSON 변환 시 이미 제거됨, 공백만 입력하면 0자 → 길이 검사에서 거부
public record SignupRequest(
        @NotNull @TextLength(min = NICKNAME_MIN, max = NICKNAME_MAX) String nickname) {
}
