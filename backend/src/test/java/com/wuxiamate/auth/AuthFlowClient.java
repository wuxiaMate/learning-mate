package com.wuxiamate.auth;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 인증 흐름 통합 테스트용 HTTP 클라이언트 (브라우저 하나를 흉내)
 * - 세션 쿠키를 직접 주고받음, 로그인 시 세션 ID가 바뀌면 새 쿠키로 교체
 * - 받은 쿠키 값은 sessionCookies에 모아 테스트 정리 때 세션 삭제에 사용
 * - 소셜 제공자(OAuthClient)는 테스트에서 가짜로 대체해 둔 상태를 전제
 */
class AuthFlowClient {

	private static final Pattern STATE = Pattern.compile("state=([0-9a-f-]+)");

	private final int port;
	private final List<String> sessionCookies;
	private final HttpClient http = HttpClient.newHttpClient();
	private String cookie;

	AuthFlowClient(int port, List<String> sessionCookies) {
		this.port = port;
		this.sessionCookies = sessionCookies;
	}

	/**
	 * 소셜 로그인 (Google, 인가 코드 test-code)
	 * 1. 인가 URL 발급 → 응답 URL에서 state 추출
	 * 2. 같은 state로 콜백 요청, 콜백 응답 반환
	 */
	HttpResponse<String> login() throws Exception {
		HttpResponse<String> url = send("GET", "/api/auth/oauth/google/authorize-url", null);
		Matcher matcher = STATE.matcher(url.body());
		if (!matcher.find()) {
			throw new IllegalStateException("인가 URL에 state 없음: " + url.body());
		}
		String body = "{\"code\":\"test-code\",\"state\":\"" + matcher.group(1) + "\"}";
		return send("POST", "/api/auth/oauth/google/callback", body);
	}

	/**
	 * 요청 전송
	 * 1. json이 있으면 application/json 본문으로 전송
	 * 2. 갖고 있는 세션 쿠키 첨부
	 * 3. 응답에 새 SESSION 쿠키가 있으면 교체하고 정리 목록에 추가
	 */
	HttpResponse<String> send(String method, String path, String json) throws Exception {
		HttpRequest.Builder req = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
		if (json == null) {
			req.method(method, HttpRequest.BodyPublishers.noBody());
		}
		else {
			req.header("Content-Type", "application/json").method(method, HttpRequest.BodyPublishers.ofString(json));
		}
		if (cookie != null) {
			req.header("Cookie", cookie);
		}

		HttpResponse<String> res = http.send(req.build(), HttpResponse.BodyHandlers.ofString());
		res.headers().firstValue("Set-Cookie")
				.filter(value -> value.startsWith("SESSION="))
				.ifPresent(value -> {
					cookie = value.substring(0, value.indexOf(';'));
					sessionCookies.add(cookie.substring("SESSION=".length()));
				});
		return res;
	}
}
