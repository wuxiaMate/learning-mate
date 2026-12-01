package com.wuxiamate.auth.oauth;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;

import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;

import tools.jackson.databind.JsonNode;

@Component
public class OAuthClient {
	private final RestClient client;
	private final Environment environment;
	private final String baseRedirectUri;

	public OAuthClient(
		Environment environment,
		@Value("${oauth.base-redirect-uri}") String baseRedirectUri
	) {
		// 토큰과 프로필 요청에 사용할 HTTP 클라이언트를 만든다. 연결은 5초, 응답 읽기는 10초로 제한한다.
		var httpClient = HttpClient
				.newBuilder()
				.connectTimeout(Duration.ofSeconds(5)).build();
		var requestFactory = new JdkClientHttpRequestFactory(httpClient);
		requestFactory.setReadTimeout(Duration.ofSeconds(10));
		this.client = RestClient.builder().requestFactory(requestFactory).build();
		this.environment = environment;
		this.baseRedirectUri = baseRedirectUri;
	}

	public String authorizeUrl(OAuthProvider provider, String state) {
		// 제공자의 기본 인가 주소에 OAuth 요청에 필요한 쿼리 파라미터를 추가한다.
		var builder = UriComponentsBuilder
				.fromUriString(provider.authorizeUrl)
				.queryParam("client_id", "{clientId}")
				.queryParam("redirect_uri", "{redirectUri}")
				.queryParam("response_type", "code")
				.queryParam("state", "{state}");

		// scope가 설정된 제공자에게만 요청할 권한 목록을 전달한다.
		if (!provider.scope.isEmpty()) {
			builder.queryParam("scope", "{scope}");
		}

		// 중괄호로 표시한 자리에 실제 값을 채워 넣고, URL에 맞게 인코딩한다.
		return builder
				.encode()
				.buildAndExpand(Map.of(
					"clientId", clientId(provider),
					"redirectUri", redirectUri(provider),
					"state", state,
					"scope", provider.scope)
				).toUriString();
	}

	public OAuthProfile fetchProfile(OAuthProvider provider, String code, String state) {
		// 인가 코드를 액세스 토큰으로 교환하고, Bearer 토큰을 붙여 제공자의 프로필 API를 호출한다.
		String token = exchangeCode(provider, code, state);
		JsonNode profile;

		try {
			// profile 예시. {"sub": "123456", "email": "user@example.com", "name": "홍길동"}
			profile = client
					.get()
					.uri(provider.profileUrl)
					.headers(headers -> headers.setBearerAuth(token))
					.retrieve()
					.body(JsonNode.class);
		} catch (RestClientException ex) {
			throw new BusinessException(ErrorCode.OAUTH_PROVIDER_ERROR);
		}

		if (profile == null) {
			throw new BusinessException(ErrorCode.OAUTH_PROVIDER_ERROR);
		}

		// 제공자마다 다른 JSON 필드를 공통 OAuthProfile 형태로 변환한다.
		OAuthProfile result = switch (provider) {
		case GOOGLE ->
			new OAuthProfile(text(profile.path("sub")),
					text(profile.path("email")),
					text(profile.path("name")));
		case KAKAO ->
			new OAuthProfile(profile.path("id").isIntegralNumber() ? profile.path("id").asString() : null,
				text(profile.path("kakao_account").path("email")),
				text(profile.path("kakao_account").path("profile").path("nickname")));
		case NAVER -> {
			JsonNode account = profile.path("response");
			yield new OAuthProfile(text(account.path("id")), text(account.path("email")),
					text(account.path("nickname")));
		}
		};

		// 제공자 사용자 ID는 우리 서비스의 소셜 계정을 조회하는 데 필요하다.
		if (result.providerUserId() == null || result.providerUserId().isBlank()) {
			throw new BusinessException(ErrorCode.OAUTH_PROVIDER_ERROR);
		}
		return result;
	}

	private String exchangeCode(OAuthProvider provider, String code, String state) {
		// Spring Environment에서 제공자별 비밀값을 읽는다. 예를 들어 구글은 oauth.google.client-secret을 사용한다.
		// 설정을 찾지 못하면 기본값인 빈 문자열을 받아 OAUTH_NOT_CONFIGURED 오류로 처리한다.
		String secret = environment.getProperty("oauth." + provider.path + ".client-secret", "");
		if (secret.isBlank()) {
			throw new BusinessException(ErrorCode.OAUTH_NOT_CONFIGURED);
		}

		// 토큰 요청에 앱 정보, 인가 코드, 인가 요청과 같은 redirect URI를 담는다.
		var form = new LinkedMultiValueMap<String, String>();
		form.add("grant_type", "authorization_code");
		form.add("client_id", clientId(provider));
		form.add("client_secret", secret);
		form.add("code", code);
		form.add("redirect_uri", redirectUri(provider));
		// 네이버 토큰 요청에는 콜백으로 받은 state도 함께 보낸다.
		if (provider == OAuthProvider.NAVER) {
			form.add("state", state);
		}

		JsonNode response;

		try {
			// 제공자의 토큰 API에 application/x-www-form-urlencoded 형식으로 POST한다.
			response = client.post()
					.uri(provider.tokenUrl)
					.contentType(MediaType.APPLICATION_FORM_URLENCODED)
					.body(form)
					.retrieve()
					.body(JsonNode.class);
		} catch (RestClientResponseException ex) {
			// 429를 제외한 4xx는 로그인 실패로 처리하고, 나머지 HTTP 오류는 제공자 오류로 처리한다.
			var status = ex.getStatusCode();
			throw new BusinessException(status.is4xxClientError() && status.value() != 429 ? ErrorCode.OAUTH_FAILED
					: ErrorCode.OAUTH_PROVIDER_ERROR);
		} catch (RestClientException ex) {
			throw new BusinessException(ErrorCode.OAUTH_PROVIDER_ERROR);
		}

		if (response == null) {
			throw new BusinessException(ErrorCode.OAUTH_PROVIDER_ERROR);
		}

		// 응답 본문에 OAuth 오류가 있으면 액세스 토큰을 꺼내기 전에 처리한다.
		String error = text(response.path("error"));
		if (error != null) {
			throw new BusinessException("server_error".equals(error) || "temporarily_unavailable".equals(error)
					? ErrorCode.OAUTH_PROVIDER_ERROR
					: ErrorCode.OAUTH_FAILED);
		}

		String token = text(response.path("access_token"));
		if (token == null || token.isBlank()) {
			throw new BusinessException(ErrorCode.OAUTH_PROVIDER_ERROR);
		}
		return token;
	}

	// 인가 URL과 토큰 요청에서 사용할 공개 앱 식별자를 같은 설정에서 읽는다.
	private String clientId(OAuthProvider provider) {
		String id = environment.getProperty("oauth." + provider.path + ".client-id", "");
		if (id.isBlank()) {
			throw new BusinessException(ErrorCode.OAUTH_NOT_CONFIGURED);
		}
		return id;
	}


	// 기본 콜백 주소 뒤에 제공자 경로를 붙인다. 제공자는 인증을 마친 브라우저를 이 Vue 주소로 돌려보낸다.
	private String redirectUri(OAuthProvider provider) {
		return baseRedirectUri + "/" + provider.path;
	}

	// 선택 필드가 비어 있거나 JSON 문자열 타입이 아니면 null로 읽는다.
	private String text(JsonNode node) {
		return node.isString() ? node.asString() : null;
	}
}
