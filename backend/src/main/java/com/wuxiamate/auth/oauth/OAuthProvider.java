package com.wuxiamate.auth.oauth;

import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;

// 제공자별 URL 경로 값, 인가·토큰·프로필 주소, 요청 권한 정의
public enum OAuthProvider {
	GOOGLE("google", "https://accounts.google.com/o/oauth2/v2/auth", "https://oauth2.googleapis.com/token",
			"https://openidconnect.googleapis.com/v1/userinfo", "openid email profile"),
	KAKAO("kakao", "https://kauth.kakao.com/oauth/authorize", "https://kauth.kakao.com/oauth/token",
			"https://kapi.kakao.com/v2/user/me", ""),
	NAVER("naver", "https://nid.naver.com/oauth2.0/authorize", "https://nid.naver.com/oauth2.0/token",
			"https://openapi.naver.com/v1/nid/me", "");

	final String path;
	final String authorizeUrl;
	final String tokenUrl;
	final String profileUrl;
	final String scope;

	OAuthProvider(String path, String authorizeUrl, String tokenUrl, String profileUrl, String scope) {
		this.path = path;
		this.authorizeUrl = authorizeUrl;
		this.tokenUrl = tokenUrl;
		this.profileUrl = profileUrl;
		this.scope = scope;
	}

	// URL 문자열 → 제공자 enum 변환, 모르는 값은 오류
	public static OAuthProvider fromPath(String path) {
		return switch (path) {
		case "google" -> GOOGLE;
		case "kakao" -> KAKAO;
		case "naver" -> NAVER;
		default -> throw new BusinessException(ErrorCode.UNSUPPORTED_PROVIDER);
		};
	}
}
