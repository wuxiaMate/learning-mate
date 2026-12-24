package com.wuxiamate.user.dto.response;

/**
 * 마케팅 수신 설정 응답
 * - 현재 수신 여부와 시행 중인 약관 버전, 수신 안내 문구
 */
public record MarketingConsentResponse(boolean agreed, String version, String summary) {
}
