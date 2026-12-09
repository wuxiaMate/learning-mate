package com.wuxiamate.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.wuxiamate.auth.oauth.OAuthClient;
import com.wuxiamate.auth.oauth.OAuthProfile;
import com.wuxiamate.auth.oauth.OAuthProvider;
import com.wuxiamate.terms.TermsCatalog;
import com.wuxiamate.user.service.AccountPurgeService;

/**
 * 탈퇴 계정 복구 검증
 * - 준비: 정상 가입 후 DB에서 탈퇴 신청 상태로 바꿈 (탈퇴 기능은 아직 없음)
 * - 흐름: 같은 소셜 계정으로 다시 로그인 → 복구 화면 → [복구] 또는 [새로 시작]
 * - 소셜 제공자 호출(OAuthClient)만 가짜로 대체, 나머지는 실제 서버·MySQL 테스트 DB 사용
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles({"local", "test"})
class AccountRecoveryTest {

	@LocalServerPort
	private int port;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private TermsCatalog termsCatalog;

	@Autowired
	private AccountPurgeService accountPurgeService;

	@MockitoBean
	private OAuthClient oauthClient;

	private final String providerUserId = "recovery-test-" + UUID.randomUUID();
	private final List<String> sessionCookies = new ArrayList<>();

	@BeforeEach
	void fakeProvider() {
		when(oauthClient.authorizeUrl(any(), anyString()))
				.thenAnswer(call -> "https://oauth.test/authorize?state=" + call.getArgument(1));
		when(oauthClient.fetchProfile(eq(OAuthProvider.GOOGLE), eq("test-code"), anyString()))
				.thenReturn(new OAuthProfile(providerUserId, null, "청운"));
	}

	@AfterEach
	void cleanUp() {
		jdbc.queryForList("SELECT user_id FROM social_accounts WHERE provider_user_id = ?", String.class, providerUserId)
				.stream().map(UUID::fromString).forEach(accountPurgeService::purge);
		for (String value : sessionCookies) {
			String sessionId = new String(Base64.getDecoder().decode(value), StandardCharsets.UTF_8);
			jdbc.update("DELETE FROM SPRING_SESSION WHERE session_id = ?", sessionId);
		}
	}

	@Test
	void 탈퇴_30일_이내면_로그인하지_않고_복구_화면_정보를_준다() throws Exception {
		String nickname = signUpThenWithdraw(Duration.ofDays(3));
		AuthFlowClient browser = newBrowser();

		HttpResponse<String> callback = browser.login();
		assertThat(callback.statusCode()).isEqualTo(200);
		assertThat(callback.body()).contains("RECOVERY_AVAILABLE");
		assertThat(browser.send("GET", "/api/auth/me", null).statusCode()).isEqualTo(401);

		HttpResponse<String> recovery = browser.send("GET", "/api/auth/recovery", null);
		assertThat(recovery.statusCode()).isEqualTo(200);
		assertThat(recovery.body()).contains("\"nickname\":\"" + nickname + "\"", "\"recoverableUntil\"");
	}

	@Test
	void 복구하면_탈퇴_신청이_취소되고_로그인된다() throws Exception {
		signUpThenWithdraw(Duration.ofDays(3));
		AuthFlowClient browser = newBrowser();
		browser.login();

		HttpResponse<String> restored = browser.send("POST", "/api/auth/recovery/restore", null);
		assertThat(restored.statusCode()).isEqualTo(200);

		Map<String, Object> user = jdbc.queryForMap(
				"SELECT status, withdrawn_at FROM users WHERE id = ?", userId());
		assertThat(user).containsEntry("status", "ACTIVE");
		assertThat(user.get("withdrawn_at")).isNull();
		assertThat(browser.send("GET", "/api/auth/me", null).statusCode()).isEqualTo(200);
	}

	@Test
	void 다른_브라우저에서_이미_복구한_계정은_새로_시작할_수_없다() throws Exception {
		signUpThenWithdraw(Duration.ofDays(3));
		String originalUserId = userId();
		AuthFlowClient restoredBrowser = newBrowser();
		AuthFlowClient staleBrowser = newBrowser();
		assertThat(restoredBrowser.login().body()).contains("RECOVERY_AVAILABLE");
		assertThat(staleBrowser.login().body()).contains("RECOVERY_AVAILABLE");
		assertThat(restoredBrowser.send("POST", "/api/auth/recovery/restore", null).statusCode()).isEqualTo(200);

		var restart = staleBrowser.send("POST", "/api/auth/recovery/restart", null);
		assertThat(restart.statusCode()).isEqualTo(400);
		assertThat(restart.body()).contains("RECOVERY_SESSION_EXPIRED");
		assertThat(userId()).isEqualTo(originalUserId);
		assertThat(restoredBrowser.send("GET", "/api/auth/me", null).statusCode()).isEqualTo(200);
	}

	@Test
	void 새로_시작하면_옛_계정과_기록을_지우고_가입부터_다시_한다() throws Exception {
		signUpThenWithdraw(Duration.ofDays(3));
		String oldUserId = userId();
		AuthFlowClient browser = newBrowser();
		browser.login();

		HttpResponse<String> restarted = browser.send("POST", "/api/auth/recovery/restart", null);
		assertThat(restarted.statusCode()).isEqualTo(200);
		assertThat(restarted.body()).contains("SIGNUP_REQUIRED", "\"suggestedNickname\":\"청운\"");
		for (String table : List.of("user_terms_agreements", "user_daily_goals", "user_settings", "user_growth",
				"social_accounts")) {
			assertThat(jdbc.queryForObject("SELECT count(*) FROM " + table + " WHERE user_id = ?", Integer.class,
					oldUserId)).as(table).isZero();
		}
		assertThat(jdbc.queryForObject("SELECT count(*) FROM users WHERE id = ?", Integer.class, oldUserId)).isZero();

		assertThat(browser.send("POST", "/api/auth/signup/terms", termsJson()).statusCode()).isEqualTo(204);
		assertThat(browser.send("POST", "/api/auth/signup", signupJson(randomNickname())).statusCode()).isEqualTo(201);
		assertThat(userId()).isNotEqualTo(oldUserId);
	}

	@Test
	void 탈퇴_30일이_지났으면_옛_계정을_지우고_가입부터_한다() throws Exception {
		signUpThenWithdraw(Duration.ofDays(31));
		String oldUserId = userId();

		HttpResponse<String> callback = newBrowser().login();
		assertThat(callback.body()).contains("SIGNUP_REQUIRED");
		assertThat(jdbc.queryForObject("SELECT count(*) FROM users WHERE id = ?", Integer.class, oldUserId)).isZero();
	}

	@Test
	void 복구_대기_정보_없이_복구_API를_부르면_400() throws Exception {
		AuthFlowClient browser = newBrowser();
		for (HttpResponse<String> res : List.of(
				browser.send("GET", "/api/auth/recovery", null),
				browser.send("POST", "/api/auth/recovery/restore", null),
				browser.send("POST", "/api/auth/recovery/restart", null))) {
			assertThat(res.statusCode()).isEqualTo(400);
			assertThat(res.body()).contains("\"code\":\"RECOVERY_SESSION_EXPIRED\"");
		}
	}

	private AuthFlowClient newBrowser() {
		return new AuthFlowClient(port, sessionCookies);
	}

	/**
	 * 테스트 준비: 정상 가입 후 탈퇴 신청 상태로 바꿈
	 * 1. 로그인 → 약관 동의 → 가입 (무호 무작위, 화산파)
	 * 2. DB에서 status = WITHDRAWN, withdrawn_at = 지금 - ago
	 * 3. 가입한 무호 반환
	 */
	private String signUpThenWithdraw(Duration ago) throws Exception {
		AuthFlowClient browser = newBrowser();
		browser.login();
		browser.send("POST", "/api/auth/signup/terms", termsJson());
		String nickname = randomNickname();
		assertThat(browser.send("POST", "/api/auth/signup", signupJson(nickname)).statusCode()).isEqualTo(201);

		jdbc.update("UPDATE users SET status = 'WITHDRAWN', withdrawn_at = ? WHERE id = ?",
				LocalDateTime.ofInstant(Instant.now().minus(ago), ZoneOffset.UTC), userId());
		return nickname;
	}

	private String userId() {
		return jdbc.queryForObject(
				"SELECT user_id FROM social_accounts WHERE provider_user_id = ?", String.class, providerUserId);
	}

	private String termsJson() {
		List<String> items = termsCatalog.items().stream()
				.map(item -> "{\"type\":\"" + item.type() + "\",\"version\":\"" + item.version() + "\",\"agreed\":true}")
				.toList();
		return "{\"agreements\":[" + String.join(",", items) + "]}";
	}

	private String signupJson(String nickname) {
		return "{\"nickname\":\"" + nickname + "\",\"sect\":\"HWASAN\"}";
	}

	private String randomNickname() {
		return "복구" + ThreadLocalRandom.current().nextInt(100_000, 1_000_000);
	}
}
