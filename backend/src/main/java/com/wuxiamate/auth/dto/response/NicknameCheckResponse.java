package com.wuxiamate.auth.dto.response;

/**
 * 무호 사용 가능 여부
 * - available: 쓸 수 있으면 true, 이미 쓰는 무호(대소문자 무시)면 false
 */
public record NicknameCheckResponse(boolean available) {
}
