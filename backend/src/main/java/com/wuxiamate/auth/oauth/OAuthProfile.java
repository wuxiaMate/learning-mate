package com.wuxiamate.auth.oauth;

public record OAuthProfile(String providerUserId, String email, String nickname) {
}