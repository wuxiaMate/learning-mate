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
		// 토큰·프로필 요청용 HTTP 클라이언트 (연결 5초, 읽기 10초 제한)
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
		// 제공자 인가 주소에 OAuth 쿼리 파라미터 추가
		var builder = UriComponentsBuilder
				.fromUriString(provider.authorizeUrl)
				.queryParam("client_id", "{clientId}")
				.queryParam("redirect_uri", "{redirectUri}")
				.queryParam("response_type", "code")
				.queryParam("state", "{state}");

		// scope가 설정된 제공자만 권한 목록 전달
		if (!provider.scope.isEmpty()) {
			builder.queryParam("scope", "{scope}");
		}

		// 중괄호 자리에 값 채우고 URL 인코딩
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
		// 인가 코드 → 액세스 토큰 교환 후 Bearer 토큰으로 프로필 API 호출
		return profile(provider, exchangeCode(provider, code, state));
	}

	public String withdrawalUrl(OAuthProvider provider, String state) {
		return authorizeUrl(provider, state) + switch (provider) {
			case GOOGLE -> "&prompt=select_account";
			case KAKAO -> "&prompt=login";
			case NAVER -> "&auth_type=reauthenticate";
		};
	}

	// 탈퇴 요청에서 받은 일회성 코드로만 처리한다. 토큰은 DB나 로그인 세션에 남기지 않는다.
	public void verifyAndUnlink(OAuthProvider provider, String code, String state, String expectedId) {
		String token = exchangeCode(provider, code, state);
		if (!profile(provider, token).providerUserId().equals(expectedId)) {
			throw new BusinessException(ErrorCode.WITHDRAWAL_ACCOUNT_MISMATCH);
		}
		try {
			if (provider == OAuthProvider.KAKAO) {
				var result = client.post().uri("https://kapi.kakao.com/v1/user/unlink")
						.headers(headers -> headers.setBearerAuth(token))
						.contentType(MediaType.APPLICATION_FORM_URLENCODED).retrieve().body(JsonNode.class);
				if (result == null || !result.path("id").isIntegralNumber()
						|| !expectedId.equals(result.path("id").asString())) {
					throw new BusinessException(ErrorCode.UNLINK_FAILED);
				}
				return;
			}
			var form = new LinkedMultiValueMap<String, String>();
			form.add("token", token);
			String endpoint = "https://oauth2.googleapis.com/revoke";
			if (provider == OAuthProvider.NAVER) {
				endpoint = "https://nid.naver.com/oauth2.0/revoke";
				form.add("client_id", clientId(provider));
				form.add("client_secret", environment.getRequiredProperty("oauth.naver.client-secret"));
				form.add("token_type_hint", "access_token");
			}
			var response = client.post().uri(endpoint).contentType(MediaType.APPLICATION_FORM_URLENCODED)
					.body(form).retrieve().toBodilessEntity();
			if (response.getStatusCode().value() != 200) throw new BusinessException(ErrorCode.UNLINK_FAILED);
		} catch (RestClientException failure) {
			throw new BusinessException(ErrorCode.UNLINK_FAILED);
		}
	}

	private OAuthProfile profile(OAuthProvider provider, String token) {
		JsonNode profile;

		try {
			// profile 예시: {"sub": "123456", "email": "user@example.com", "name": "홍길동"}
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

		// 제공자별 JSON 필드 → 공통 OAuthProfile 변환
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

		// 제공자 사용자 ID: 소셜 계정 조회 키 (필수)
		if (result.providerUserId() == null || result.providerUserId().isBlank()) {
			throw new BusinessException(ErrorCode.OAUTH_PROVIDER_ERROR);
		}
		return result;
	}

	private String exchangeCode(OAuthProvider provider, String code, String state) {
		// 제공자별 비밀값 조회 (예: oauth.google.client-secret)
		// 설정이 없으면 빈 문자열 → OAUTH_NOT_CONFIGURED
		String secret = environment.getProperty("oauth." + provider.path + ".client-secret", "");
		if (secret.isBlank()) {
			throw new BusinessException(ErrorCode.OAUTH_NOT_CONFIGURED);
		}

		// 토큰 요청 본문: 앱 정보, 인가 코드, 인가 요청과 같은 redirect URI
		var form = new LinkedMultiValueMap<String, String>();
		form.add("grant_type", "authorization_code");
		form.add("client_id", clientId(provider));
		form.add("client_secret", secret);
		form.add("code", code);
		form.add("redirect_uri", redirectUri(provider));
		// 네이버: 콜백으로 받은 state도 함께 전송
		if (provider == OAuthProvider.NAVER) {
			form.add("state", state);
		}

		JsonNode response;

		try {
			// 토큰 API에 application/x-www-form-urlencoded로 POST
			response = client.post()
					.uri(provider.tokenUrl)
					.contentType(MediaType.APPLICATION_FORM_URLENCODED)
					.body(form)
					.retrieve()
					.body(JsonNode.class);
		} catch (RestClientResponseException ex) {
			// 429 제외 4xx → 로그인 실패, 나머지 HTTP 오류 → 제공자 오류
			var status = ex.getStatusCode();
			throw new BusinessException(status.is4xxClientError() && status.value() != 429 ? ErrorCode.OAUTH_FAILED
					: ErrorCode.OAUTH_PROVIDER_ERROR);
		} catch (RestClientException ex) {
			throw new BusinessException(ErrorCode.OAUTH_PROVIDER_ERROR);
		}

		if (response == null) {
			throw new BusinessException(ErrorCode.OAUTH_PROVIDER_ERROR);
		}

		// 응답 본문의 OAuth 오류를 액세스 토큰 추출 전에 처리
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

	// 인가 URL·토큰 요청 공용 앱 식별자(client-id) 조회
	private String clientId(OAuthProvider provider) {
		String id = environment.getProperty("oauth." + provider.path + ".client-id", "");
		if (id.isBlank()) {
			throw new BusinessException(ErrorCode.OAUTH_NOT_CONFIGURED);
		}
		return id;
	}


	// 기본 콜백 주소 + 제공자 경로 (인증 후 브라우저 복귀 주소)
	private String redirectUri(OAuthProvider provider) {
		return baseRedirectUri + "/" + provider.path;
	}

	// 선택 필드가 없거나 문자열이 아니면 null
	private String text(JsonNode node) {
		return node.isString() ? node.asString() : null;
	}
}
