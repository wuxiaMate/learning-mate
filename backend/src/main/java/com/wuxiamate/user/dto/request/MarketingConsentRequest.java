package com.wuxiamate.user.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * 마케팅 수신 동의 또는 철회 요청
 * - 사용자가 선택한 수신 여부와 화면에 안내한 약관 버전
 */
public record MarketingConsentRequest(@NotNull Boolean agreed, @NotBlank String version) {
}
