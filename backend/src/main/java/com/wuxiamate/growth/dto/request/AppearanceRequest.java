package com.wuxiamate.growth.dto.request;

import com.wuxiamate.growth.enums.Realm;

import jakarta.validation.constraints.NotNull;

/** 인물 외형 변경 요청 (목록에 없는 경지면 JSON 변환 실패로 400 VALIDATION_FAILED) */
public record AppearanceRequest(@NotNull Realm appearance) {
}
