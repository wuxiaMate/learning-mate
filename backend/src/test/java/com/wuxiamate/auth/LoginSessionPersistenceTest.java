package com.wuxiamate.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.ArrayList;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.jdbc.core.JdbcTemplate;

import com.wuxiamate.user.entity.User;
import com.wuxiamate.user.dao.UserDao;

/**
 * 로그인 유지 검증
 * - 세션이 DB에 30일 유효로 저장, 쿠키만으로 다른 탭·서버 재시작 후에도 같은 사용자 인증
 * - 쿠키 설정은 내장 서버에서만 적용 → RANDOM_PORT, 실제 MySQL 테스트 DB 사용
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles({"local", "test"})
class LoginSessionPersistenceTest {

	private static final long THIRTY_DAYS_SECONDS = 30L * 24 * 60 * 60;

	@LocalServerPort
	private int port;

	@Autowired
	private UserDao userDao;

	@Autowired
	private JdbcTemplate jdbc;

	// 쿠키 저장소 없는 클라이언트 → 테스트에서 쿠키 직접 첨부
	private final HttpClient http = HttpClient.newHttpClient();

	private UUID userId;

	@AfterEach
	void cleanUp() {
		if (userId != null) {
			jdbc.update("DELETE FROM SPRING_SESSION WHERE principal_name = ?", String.valueOf(userId));
			userDao.deleteById(userId);
		}
	}

	@Test
	void 로그인_세션은_DB에_30일로_저장되고_쿠키로_다시_들어온다() throws Exception {
		String nickname = "세션" + ThreadLocalRandom.current().nextInt(100_000, 1_000_000);
		User user = User.signUp(nickname, User.Sect.HWASAN, Instant.now());
		userDao.insert(user);
		userId = user.getId();

		HttpResponse<String> login = http.send(HttpRequest.newBuilder(uri("/api/dev/login"))
				.header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString("{\"nickname\":\"" + nickname + "\"}"))
				.build(), HttpResponse.BodyHandlers.ofString());
		assertThat(login.statusCode()).isEqualTo(200);

		// 쿠키 수명이 있어야 브라우저 종료 후에도 유지
		String setCookie = login.headers().firstValue("Set-Cookie").orElseThrow();
		assertThat(setCookie)
			.startsWith("SESSION=")
			.contains("Max-Age=" + 365L * 24 * 60 * 60)
			.contains("HttpOnly")
			.contains("SameSite=Lax");
		String cookie = setCookie.substring(0, setCookie.indexOf(';'));

		// DB 세션의 사용자 색인·30일 유효 기간 확인
		Long maxInactive = jdbc.queryForObject(
			"SELECT max_inactive_interval FROM SPRING_SESSION WHERE principal_name = ?",
			Long.class, String.valueOf(userId));
		assertThat(maxInactive).isEqualTo(THIRTY_DAYS_SECONDS);

		// 같은 쿠키 요청(다른 탭, 서버 재시작 후) → 로그인 상태
		assertThat(me(cookie)).isEqualTo(200);
		// 쿠키가 없으면 401
		assertThat(me(null)).isEqualTo(401);
	}

	/**
	 * 현재 브라우저의 로그아웃 범위 검증
	 * 1. 같은 계정으로 독립 세션 두 개 생성
	 * 2. 첫 세션을 로그아웃하고 기존 쿠키로 접근 시 401 확인
	 * 3. 두 번째 세션은 200으로 계속 접근 가능한지 확인
	 */
	@Test
	void 로그아웃하면_현재_세션만_종료된다() throws Exception {
		String nickname = "세션" + ThreadLocalRandom.current().nextInt(100_000, 1_000_000);
		User user = User.signUp(nickname, User.Sect.HWASAN, Instant.now());
		userDao.insert(user);
		userId = user.getId();
		AuthFlowClient first = new AuthFlowClient(port, new ArrayList<>());
		AuthFlowClient second = new AuthFlowClient(port, new ArrayList<>());
		String body = "{\"nickname\":\"" + nickname + "\"}";
		HttpResponse<String> login = first.send("POST", "/api/dev/login", body);
		assertThat(login.statusCode()).isEqualTo(200);
		assertThat(second.send("POST", "/api/dev/login", body).statusCode()).isEqualTo(200);
		String firstCookie = login.headers().firstValue("Set-Cookie").orElseThrow().split(";", 2)[0];

		assertThat(first.send("POST", "/api/auth/logout", null).statusCode()).isEqualTo(204);
		assertThat(me(firstCookie)).isEqualTo(401);
		assertThat(second.send("GET", "/api/auth/me", null).statusCode()).isEqualTo(200);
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
