package com.wuxiamate.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.concurrent.ThreadLocalRandom;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

import com.wuxiamate.user.entity.User;
import com.wuxiamate.user.repository.UserRepository;

/**
 * 로그인 유지 (00 ERD v0.5 8장): 로그인 세션이 DB에 30일짜리로 저장되고,
 * 쿠키만 있으면 다른 탭이나 서버 재시작 뒤에도 같은 사용자로 들어오는지 확인해요.
 * 쿠키 설정은 실제 내장 서버가 떠야 적용돼서 RANDOM_PORT로 띄워요. 실제 PostgreSQL(docker compose)을 써요.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class LoginSessionPersistenceTest {

	private static final long THIRTY_DAYS_SECONDS = 30L * 24 * 60 * 60;

	@LocalServerPort
	private int port;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private JdbcTemplate jdbc;

	// 쿠키 저장소가 없는 클라이언트라서 쿠키는 테스트가 직접 붙여요
	private final HttpClient http = HttpClient.newHttpClient();

	private Long userId;

	@AfterEach
	void cleanUp() {
		if (userId != null) {
			jdbc.update("DELETE FROM spring_session WHERE principal_name = ?", String.valueOf(userId));
			userRepository.deleteById(userId);
		}
	}

	@Test
	void 로그인_세션은_DB에_30일로_저장되고_쿠키로_다시_들어온다() throws Exception {
		String nickname = "세션" + ThreadLocalRandom.current().nextInt(100_000, 1_000_000);
		userId = userRepository.save(User.signUp(nickname, Instant.now())).getId();

		HttpResponse<String> login = http.send(HttpRequest.newBuilder(uri("/api/dev/login"))
				.header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString("{\"userId\":" + userId + "}"))
				.build(), HttpResponse.BodyHandlers.ofString());
		assertThat(login.statusCode()).isEqualTo(200);

		// 쿠키에 수명이 있어야 브라우저를 닫아도 남아요
		String setCookie = login.headers().firstValue("Set-Cookie").orElseThrow();
		assertThat(setCookie)
			.startsWith("SESSION=")
			.contains("Max-Age=" + 365L * 24 * 60 * 60)
			.contains("HttpOnly")
			.contains("SameSite=Lax");
		String cookie = setCookie.substring(0, setCookie.indexOf(';'));

		// 세션이 DB에 사용자 색인과 30일 유효 기간으로 남았는지
		Long maxInactive = jdbc.queryForObject(
			"SELECT max_inactive_interval FROM spring_session WHERE principal_name = ?",
			Long.class, String.valueOf(userId));
		assertThat(maxInactive).isEqualTo(THIRTY_DAYS_SECONDS);

		// 같은 쿠키로 오면 (다른 탭, 서버 재시작 뒤) 로그인 상태예요
		assertThat(me(cookie)).isEqualTo(200);
		// 쿠키가 없으면 401
		assertThat(me(null)).isEqualTo(401);
	}

	private int me(String cookie) throws Exception {
		HttpRequest.Builder req = HttpRequest.newBuilder(uri("/api/auth/me")).GET();
		if (cookie != null) {
			req.header("Cookie", cookie);
		}
		return http.send(req.build(), HttpResponse.BodyHandlers.discarding()).statusCode();
	}

	private URI uri(String path) {
		return URI.create("http://localhost:" + port + path);
	}
}
