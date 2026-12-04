package com.wuxiamate.auth.oauth;

// 제공자 프로필 중 계정 조회용 ID와 가입 화면용 정보
public record OAuthProfile(String providerUserId, String email, String nickname) {
}