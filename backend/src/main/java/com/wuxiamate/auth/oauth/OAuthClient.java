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
		var builder = UriComponentsBuilder
				.fromUriString(provider.authorizeUrl)
				.queryParam("client_id", "{clientId}")
				.queryParam("redirect_uri", "{redirectUri}")
				.queryParam("response_type", "code")
				.queryParam("state", "{state}");

		if (!provider.scope.isEmpty()) {
			builder.queryParam("scope", "{scope}");
		}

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
		String token = exchangeCode(provider, code, state);
		JsonNode profile;

		try {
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

		OAuthProfile result = switch (provider) {
		case GOOGLE ->
			new OAuthProfile(text(profile.path("sub")),
					text(profile.path("email")),
					text(profile.path("name")));
		case KAKAO -> new OAuthProfile(profile.path("id").isIntegralNumber() ? profile.path("id").asString() : null,
				text(profile.path("kakao_account").path("email")),
				text(profile.path("kakao_account").path("profile").path("nickname")));
		case NAVER -> {
			JsonNode account = profile.path("response");
			yield new OAuthProfile(text(account.path("id")), text(account.path("email")),
					text(account.path("nickname")));
		}
		};

		if (result.providerUserId() == null || result.providerUserId().isBlank()) {
			throw new BusinessException(ErrorCode.OAUTH_PROVIDER_ERROR);
		}
		return result;
	}

	private String exchangeCode(OAuthProvider provider, String code, String state) {
		String secret = environment.getProperty("oauth." + provider.path + ".client-secret", "");
		if (secret.isBlank()) {
			throw new BusinessException(ErrorCode.OAUTH_NOT_CONFIGURED);
		}

		var form = new LinkedMultiValueMap<String, String>();
		form.add("grant_type", "authorization_code");
		form.add("client_id", clientId(provider));
		form.add("client_secret", secret);
		form.add("code", code);
		form.add("redirect_uri", redirectUri(provider));
		if (provider == OAuthProvider.NAVER) {
			form.add("state", state);
		}

		JsonNode response;
		try {
			response = client.post()
					.uri(provider.tokenUrl)
					.contentType(MediaType.APPLICATION_FORM_URLENCODED)
					.body(form)
					.retrieve()
					.body(JsonNode.class);
		} catch (RestClientResponseException ex) {
			var status = ex.getStatusCode();
			throw new BusinessException(status.is4xxClientError() && status.value() != 429 ? ErrorCode.OAUTH_FAILED
					: ErrorCode.OAUTH_PROVIDER_ERROR);
		} catch (RestClientException ex) {
			throw new BusinessException(ErrorCode.OAUTH_PROVIDER_ERROR);
		}

		if (response == null) {
			throw new BusinessException(ErrorCode.OAUTH_PROVIDER_ERROR);
		}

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

	private String clientId(OAuthProvider provider) {
		String id = environment.getProperty("oauth." + provider.path + ".client-id", "");
		if (id.isBlank()) {
			throw new BusinessException(ErrorCode.OAUTH_NOT_CONFIGURED);
		}
		return id;
	}


	private String redirectUri(OAuthProvider provider) {
		return baseRedirectUri + "/" + provider.path;
	}

	private String text(JsonNode node) {
		return node.isString() ? node.asString() : null;
	}
}
