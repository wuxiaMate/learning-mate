package com.wuxiamate.auth.dto.request;

import static com.wuxiamate.global.validation.InputLimits.NICKNAME_MAX;
import static com.wuxiamate.global.validation.InputLimits.NICKNAME_MIN;

import com.wuxiamate.global.validation.TextLength;

import jakarta.validation.constraints.NotNull;

/**
 * 무호 사용 가능 여부 확인 요청
 * - 가입 완료와 같은 무호 규칙 (앞뒤 공백 제거, 2~12자)
 */
public record NicknameCheckRequest(
		@NotNull @TextLength(min = NICKNAME_MIN, max = NICKNAME_MAX) String nickname) {
}
