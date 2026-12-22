package com.wuxiamate.user.dto.request;

import com.wuxiamate.user.dto.Occupation;

import jakarta.validation.constraints.NotNull;

/** 직업 입력·변경 요청 (목록에 없는 값이면 JSON 변환 실패로 400 VALIDATION_FAILED) */
public record OccupationRequest(@NotNull Occupation occupation) {
}
