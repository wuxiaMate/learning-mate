package com.wuxiamate.auth.dto.request;

import static com.wuxiamate.global.validation.InputLimits.NICKNAME_MAX;
import static com.wuxiamate.global.validation.InputLimits.NICKNAME_MIN;

import com.wuxiamate.global.validation.TextLength;
import com.wuxiamate.user.dto.Occupation;
import com.wuxiamate.user.dto.User;

import jakarta.validation.constraints.NotNull;

/**
 * 가입 완료 요청: 무호 + 직업 + 문파 (소셜 계정 정보·약관 동의는 세션에서 조회)
 * - nickname: 앞뒤 공백은 JSON 변환 시 이미 제거, 공백만 입력하면 0자 → 길이 검사에서 거부
 * - occupation: 목록에 없는 값이면 JSON 변환 실패로 400 VALIDATION_FAILED
 * - sect: 지금은 HWASAN만 존재, 모르는 값이면 JSON 변환 실패로 400 VALIDATION_FAILED
 */
public record SignupRequest(
		@NotNull @TextLength(min = NICKNAME_MIN, max = NICKNAME_MAX) String nickname,
		@NotNull Occupation occupation,
		@NotNull User.Sect sect) {
}
