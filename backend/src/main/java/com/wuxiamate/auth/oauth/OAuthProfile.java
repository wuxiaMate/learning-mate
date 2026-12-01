package com.wuxiamate.auth.oauth;

// 제공자별 프로필 응답에서 계정 조회에 사용할 ID와 가입 화면에 필요한 정보를 추린다.
public record OAuthProfile(String providerUserId, String email, String nickname) {
}