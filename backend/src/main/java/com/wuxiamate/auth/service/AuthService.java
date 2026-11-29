package com.wuxiamate.auth.service;

import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;

import com.wuxiamate.auth.oauth.OAuthProvider;

import jakarta.servlet.http.HttpSession;

@Service
public class AuthService {
	private static final String KAKAO_AUTHORIZE_URL = "https://kauth.kakao.com/oauth/authorize";
	private static final String OAUTH_STATE = "OAUTH_STATE";

	private final String kakaoClientId;
	private final String baseRedirectUri;

	public AuthService(
			@Value("${oauth.kakao.client-id}") String kakaoClientId,
			@Value("${oauth.base-redirect-uri}") String baseRedirectUri) {
		this.kakaoClientId = kakaoClientId;
		this.baseRedirectUri = baseRedirectUri;
	}

	public String createKakaoAuthorizeUrl(HttpSession session) {
		if (kakaoClientId.isBlank()) {
			throw new IllegalStateException("oauth.kakao.client-id 설정이 필요합니다.");
		}

		String state = UUID.randomUUID().toString();
		String redirectUri = baseRedirectUri + "/kakao";

		String url = UriComponentsBuilder.fromUriString(KAKAO_AUTHORIZE_URL)
				.queryParam("client_id", "{clientId}")
				.queryParam("redirect_uri", "{redirectUri}")
				.queryParam("response_type", "code")
				.queryParam("state", "{state}")
				.encode()
				.buildAndExpand(kakaoClientId, redirectUri, state)
				.toUriString();

		session.setAttribute(OAUTH_STATE, new OAuthState(OAuthProvider.KAKAO, state));
		return url;
	}

	private record OAuthState(OAuthProvider provider, String state) {
	}
}
