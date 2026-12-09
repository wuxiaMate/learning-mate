package com.wuxiamate.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterEach;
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
import com.wuxiamate.terms.TermsType;
import com.wuxiamate.user.entity.User;
import com.wuxiamate.user.dao.UserDao;
import com.wuxiamate.user.service.AccountPurgeService;

/**
 * 가입 흐름 검증 (약관 동의, 무호 확인, 문파 선택 후 계정 생성)
 * - 흐름: 인가 URL → 콜백(가입 필요) → 약관 동의 → 무호 확인 → 가입 완료(무호·문파)
 * - 소셜 제공자 호출(OAuthClient)만 가짜로 대체, 나머지는 실제 서버·MySQL 테스트 DB 사용
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles({"local", "test"})
class SignupTermsTest {

	private static final Pattern STATE = Pattern.compile("state=([0-9a-f-]+)");

	@LocalServerPort
	private int port;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private TermsCatalog termsCatalog;

	@Autowired
	private UserDao userDao;

	@Autowired
	private AccountPurgeService accountPurgeService;

	@MockitoBean
	private OAuthClient oauthClient;

	private final HttpClient http = HttpClient.newHttpClient();

	// 테스트마다 새 소셜 계정, 정리 대상 세션 쿠키
	private final String providerUserId = "terms-test-" + UUID.randomUUID();
	private final List<String> sessionCookies = new ArrayList<>();
	private String cookie;
	private UUID existingUserId;

	@AfterEach
	void cleanUp() {
		if (existingUserId != null) {
			userDao.deleteById(existingUserId);
		}
		List<String> userIds = jdbc.queryForList(
				"SELECT user_id FROM social_accounts WHERE provider_user_id = ?", String.class, providerUserId);
		userIds.stream().map(UUID::fromString).forEach(accountPurgeService::purge);
		// 가입 전 세션은 사용자 색인이 없어 쿠키의 세션 ID로 삭제 (쿠키 값 = Base64 세션 ID)
		for (String value : sessionCookies) {
			String sessionId = new String(Base64.getDecoder().decode(value), StandardCharsets.UTF_8);
			jdbc.update("DELETE FROM SPRING_SESSION WHERE session_id = ?", sessionId);
		}
	}

	@Test
	void 약관과_처리방침은_로그인_없이_조회() throws Exception {
		HttpResponse<String> terms = send("GET", "/api/terms", null);
		assertThat(terms.statusCode()).isEqualTo(200);
		assertThat(terms.body()).contains("\"SERVICE\"", "\"PRIVACY\"", "\"AGE_14\"", "\"MARKETING\"");

		HttpResponse<String> policy = send("GET", "/api/terms/privacy-policy", null);
		assertThat(policy.statusCode()).isEqualTo(200);
		assertThat(policy.body()).contains("개인정보 처리방침", "개인정보 보호책임자");
	}

	@Test
	void 가입_대기_정보_없이_약관에_동의하면_400() throws Exception {
		HttpResponse<String> res = send("POST", "/api/auth/signup/terms", termsJson(Map.of()));
		assertError(res, 400, "SIGNUP_SESSION_EXPIRED");
	}

	@Test
	void 약관에_동의하지_않고_가입하면_400() throws Exception {
		startSignup();
		HttpResponse<String> res = send("POST", "/api/auth/signup", signupJson());
		assertError(res, 400, "TERMS_AGREEMENT_REQUIRED");
	}

	@Test
	void 필수_약관을_거부하면_400() throws Exception {
		startSignup();
		HttpResponse<String> res = send("POST", "/api/auth/signup/terms", termsJson(Map.of(TermsType.AGE_14, false)));
		assertError(res, 400, "REQUIRED_TERMS_NOT_AGREED");
	}

	@Test
	void 항목이_빠지면_400() throws Exception {
		startSignup();
		String json = "{\"agreements\":[" + agreement(TermsType.SERVICE, version(TermsType.SERVICE), true) + "]}";
		HttpResponse<String> res = send("POST", "/api/auth/signup/terms", json);
		assertError(res, 400, "VALIDATION_FAILED");
	}

	@Test
	void 지난_버전에_동의하면_409() throws Exception {
		startSignup();
		String json = "{\"agreements\":[" + String.join(",",
				agreement(TermsType.SERVICE, "2000-01-01", true),
				agreement(TermsType.PRIVACY, version(TermsType.PRIVACY), true),
				agreement(TermsType.AGE_14, version(TermsType.AGE_14), true),
				agreement(TermsType.MARKETING, version(TermsType.MARKETING), false)) + "]}";
		HttpResponse<String> res = send("POST", "/api/auth/signup/terms", json);
		assertError(res, 409, "TERMS_VERSION_OUTDATED");
	}

	@Test
	void 가입_대기_정보_없이_무호를_확인하면_400() throws Exception {
		HttpResponse<String> res = send("POST", "/api/auth/signup/nickname-check", "{\"nickname\":\"청운검객\"}");
		assertError(res, 400, "SIGNUP_SESSION_EXPIRED");
	}

	@Test
	void 아무도_안_쓰는_무호면_사용_가능() throws Exception {
		startSignup();
		HttpResponse<String> res = send("POST", "/api/auth/signup/nickname-check", nicknameJson());
		assertThat(res.statusCode()).isEqualTo(200);
		assertThat(res.body()).contains("\"available\":true");
	}

	@Test
	void 대소문자만_다른_무호도_이미_쓰는_무호() throws Exception {
		String suffix = String.valueOf(ThreadLocalRandom.current().nextInt(100_000, 1_000_000));
		User existing = User.signUp("Hwa" + suffix, User.Sect.HWASAN, Instant.now());
		userDao.insert(existing);
		existingUserId = existing.getId();
		startSignup();

		HttpResponse<String> res = send("POST", "/api/auth/signup/nickname-check",
				"{\"nickname\":\" hWA" + suffix + " \"}");
		assertThat(res.statusCode()).isEqualTo(200);
		assertThat(res.body()).contains("\"available\":false");
	}

	@Test
	void 무호_확인도_2자_미만이면_400() throws Exception {
		startSignup();
		HttpResponse<String> res = send("POST", "/api/auth/signup/nickname-check", "{\"nickname\":\"청\"}");
		assertError(res, 400, "VALIDATION_FAILED");
	}

	@Test
	void 가입하면_설정_성장_하루_목표가_함께_생긴다() throws Exception {
		startSignup();
		send("POST", "/api/auth/signup/terms", termsJson(Map.of()));
		HttpResponse<String> signup = send("POST", "/api/auth/signup", signupJson());
		assertThat(signup.statusCode()).isEqualTo(201);

		String userId = jdbc.queryForObject(
				"SELECT user_id FROM social_accounts WHERE provider_user_id = ?", String.class, providerUserId);
		assertThat(jdbc.queryForObject("SELECT sect_code FROM users WHERE id = ?", String.class, userId))
				.isEqualTo("HWASAN");
		assertThat(jdbc.queryForObject("SELECT count(*) FROM user_settings WHERE user_id = ?", Integer.class, userId))
				.isEqualTo(1);
		Map<String, Object> growth = jdbc.queryForMap(
				"SELECT inner_power, realm_code FROM user_growth WHERE user_id = ?", userId);
		assertThat(growth).containsEntry("inner_power", 0L).containsEntry("realm_code", "SAMRYU");
		Map<String, Object> goal = jdbc.queryForMap(
				"SELECT goal_minutes, effective_from FROM user_daily_goals WHERE user_id = ?", userId);
		assertThat(((Number) goal.get("goal_minutes")).intValue()).isEqualTo(120);
		assertThat(goal.get("effective_from").toString())
				.isEqualTo(LocalDate.now(ZoneId.of("Asia/Seoul")).toString());
	}

	@Test
	void 하루_목표는_같은_날_덮어쓰고_지난_목표를_보존한다() throws Exception {
		startSignup();
		send("POST", "/api/auth/signup/terms", termsJson(Map.of()));
		assertThat(send("POST", "/api/auth/signup", signupJson()).statusCode()).isEqualTo(201);

		String userId = jdbc.queryForObject(
				"SELECT user_id FROM social_accounts WHERE provider_user_id = ?", String.class, providerUserId);
		LocalDate today = jdbc.queryForObject("SELECT effective_from FROM user_daily_goals WHERE user_id = ?",
				LocalDate.class, userId);
		LocalDate yesterday = today.minusDays(1);
		jdbc.update("UPDATE user_daily_goals SET effective_from = ? WHERE user_id = ?", yesterday, userId);

		String path = "/api/users/me/daily-goals/today";
		assertError(send("PUT", path, "{\"goalMinutes\":59}"), 400, "VALIDATION_FAILED");
		assertError(send("PUT", path, "{\"goalMinutes\":1441}"), 400, "VALIDATION_FAILED");
		assertError(send("PUT", path, "{\"goalMinutes\":90.5}"), 400, "VALIDATION_FAILED");
		assertError(send("PUT", path, "{}"), 400, "VALIDATION_FAILED");

		assertThat(send("PUT", path, "{\"goalMinutes\":60}").statusCode()).isEqualTo(200);
		HttpResponse<String> updated = send("PUT", path, "{\"goalMinutes\":1440,\"effectiveFrom\":\"" + yesterday + "\"}");
		assertThat(updated.statusCode()).isEqualTo(200);
		assertThat(updated.body()).contains("\"effectiveFrom\":\"" + today + "\"", "\"goalMinutes\":1440");

		assertThat(jdbc.queryForList("""
				SELECT goal_minutes FROM user_daily_goals WHERE user_id = ? ORDER BY effective_from
				""", Integer.class, userId)).containsExactly(120, 1440);
		HttpResponse<String> history = send("GET", "/api/users/me/daily-goals", null);
		assertThat(history.statusCode()).isEqualTo(200);
		assertThat(history.body()).containsSubsequence(
				"\"effectiveFrom\":\"" + yesterday + "\"", "\"goalMinutes\":120",
				"\"effectiveFrom\":\"" + today + "\"", "\"goalMinutes\":1440");
	}

	@Test
	void 하루_목표_조회와_저장은_로그인이_필요하다() throws Exception {
		assertError(send("GET", "/api/users/me/daily-goals", null), 401, "UNAUTHENTICATED");
		assertError(send("PUT", "/api/users/me/daily-goals/today", "{\"goalMinutes\":90}"), 401, "UNAUTHENTICATED");
	}

	/**
	 * 마케팅 수신 변화와 중복 요청 검증
	 * 1. 미동의로 가입한 뒤 조회 상태와 요청 검증 오류 확인
	 * 2. 동의와 철회를 각각 반복해 최신 상태 반영 확인
	 * 3. 사용자·약관 종류 기준 세 결정만 이력에 남는지 확인
	 */
	@Test
	void 마케팅_수신_동의와_철회만_이력에_추가한다() throws Exception {
		startSignup();
		send("POST", "/api/auth/signup/terms", termsJson(Map.of(TermsType.MARKETING, false)));
		assertThat(send("POST", "/api/auth/signup", signupJson()).statusCode()).isEqualTo(201);
		String version = version(TermsType.MARKETING);
		String path = "/api/users/me/marketing-consent";

		HttpResponse<String> initial = send("GET", path, null);
		assertThat(initial.statusCode()).isEqualTo(200);
		assertThat(initial.body()).contains("\"agreed\":false", "\"version\":\"" + version + "\"");
		assertError(send("PUT", path, "{\"agreed\":true,\"version\":\"2000-01-01\"}"),
				409, "TERMS_VERSION_OUTDATED");
		assertError(send("PUT", path, "{\"version\":\"" + version + "\"}"), 400, "VALIDATION_FAILED");

		String optIn = "{\"agreed\":true,\"version\":\"" + version + "\"}";
		String optOut = "{\"agreed\":false,\"version\":\"" + version + "\"}";
		assertThat(send("PUT", path, optIn).body()).contains("\"agreed\":true");
		assertThat(send("PUT", path, optIn).statusCode()).isEqualTo(200);
		assertThat(send("GET", path, null).body()).contains("\"agreed\":true");
		assertThat(send("PUT", path, optOut).body()).contains("\"agreed\":false");
		assertThat(send("PUT", path, optOut).statusCode()).isEqualTo(200);

		assertThat(jdbc.queryForList("""
				SELECT t.agreed FROM user_terms_agreements t
				JOIN social_accounts s ON s.user_id = t.user_id
				WHERE s.provider_user_id = ? AND t.terms_type = 'MARKETING'
				ORDER BY t.decided_at, t.id
				""", Boolean.class, providerUserId)).containsExactly(false, true, false);
	}

	/**
	 * 미인증 마케팅 수신 설정 접근 검증
	 * 1. 로그인 세션 없이 조회·변경 요청 전송
	 * 2. 두 응답 모두 401 UNAUTHENTICATED 확인
	 */
	@Test
	void 마케팅_수신_조회와_변경은_로그인이_필요하다() throws Exception {
		String path = "/api/users/me/marketing-consent";
		assertError(send("GET", path, null), 401, "UNAUTHENTICATED");
		assertError(send("PUT", path, "{\"agreed\":true,\"version\":\"2026-12-07\"}"), 401, "UNAUTHENTICATED");
	}

	@Test
	void 모르는_문파로_가입하면_400() throws Exception {
		startSignup();
		send("POST", "/api/auth/signup/terms", termsJson(Map.of()));
		HttpResponse<String> res = send("POST", "/api/auth/signup", "{\"nickname\":\"무당검객\",\"sect\":\"MUDANG\"}");
		assertError(res, 400, "VALIDATION_FAILED");
	}

	@Test
	void 약관에_동의하고_가입하면_항목별_동의_이력이_남는다() throws Exception {
		startSignup();

		Instant before = Instant.now();
		HttpResponse<String> agreed = send("POST", "/api/auth/signup/terms",
				termsJson(Map.of(TermsType.MARKETING, false)));
		assertThat(agreed.statusCode()).isEqualTo(204);
		Instant after = Instant.now();

		HttpResponse<String> signup = send("POST", "/api/auth/signup", signupJson());
		assertThat(signup.statusCode()).isEqualTo(201);

		List<Map<String, Object>> rows = jdbc.queryForList("""
				SELECT t.terms_type, t.terms_version, t.agreed, t.decided_at
				FROM user_terms_agreements t
				JOIN social_accounts s ON s.user_id = t.user_id
				WHERE s.provider_user_id = ?
				""", providerUserId);
		Map<String, Map<String, Object>> byType = rows.stream()
				.collect(Collectors.toMap(row -> (String) row.get("terms_type"), row -> row));

		// 항목마다 1행, 현재 버전, 마케팅 거부도 기록
		assertThat(byType).containsOnlyKeys("SERVICE", "PRIVACY", "AGE_14", "MARKETING");
		for (TermsType type : TermsType.values()) {
			assertThat(byType.get(type.name()).get("terms_version")).isEqualTo(version(type));
			assertThat(byType.get(type.name()).get("agreed")).isEqualTo(type != TermsType.MARKETING);
		}
		// 동의 시각 = 약관 동의 요청 시각 (가입 완료 시각 아님)
		LocalDateTime decidedAt = jdbc.queryForObject("""
				SELECT MIN(t.decided_at) FROM user_terms_agreements t
				JOIN social_accounts s ON s.user_id = t.user_id
				WHERE s.provider_user_id = ?
				""", LocalDateTime.class, providerUserId);
		assertThat(decidedAt.toInstant(ZoneOffset.UTC)).isBetween(before.minusMillis(1), after.plusMillis(1));
	}

	// 인가 URL 발급 → 콜백까지 진행, 가입 대기 상태로 만듦
	private void startSignup() throws Exception {
		when(oauthClient.authorizeUrl(any(), anyString()))
				.thenAnswer(call -> "https://oauth.test/authorize?state=" + call.getArgument(1));
		when(oauthClient.fetchProfile(eq(OAuthProvider.GOOGLE), eq("test-code"), anyString()))
				.thenReturn(new OAuthProfile(providerUserId, null, "청운"));

		HttpResponse<String> url = send("GET", "/api/auth/oauth/google/authorize-url", null);
		Matcher matcher = STATE.matcher(url.body());
		assertThat(matcher.find()).isTrue();

		String body = "{\"code\":\"test-code\",\"state\":\"" + matcher.group(1) + "\"}";
		HttpResponse<String> callback = send("POST", "/api/auth/oauth/google/callback", body);
		assertThat(callback.statusCode()).isEqualTo(200);
		assertThat(callback.body()).contains("SIGNUP_REQUIRED");
	}

	// 항목별 값 지정, 지정 안 한 항목은 동의(true), 버전은 모두 현재 버전
	private String termsJson(Map<TermsType, Boolean> overrides) {
		List<String> items = new ArrayList<>();
		for (TermsType type : TermsType.values()) {
			items.add(agreement(type, version(type), overrides.getOrDefault(type, true)));
		}
		return "{\"agreements\":[" + String.join(",", items) + "]}";
	}

	private String agreement(TermsType type, String version, boolean agreed) {
		return "{\"type\":\"" + type + "\",\"version\":\"" + version + "\",\"agreed\":" + agreed + "}";
	}

	private String version(TermsType type) {
		return termsCatalog.items().stream()
				.filter(item -> item.type() == type)
				.findFirst()
				.orElseThrow()
				.version();
	}

	private String signupJson() {
		return "{\"nickname\":\"약관" + ThreadLocalRandom.current().nextInt(100_000, 1_000_000)
				+ "\",\"sect\":\"HWASAN\"}";
	}

	private String nicknameJson() {
		return "{\"nickname\":\"약관" + ThreadLocalRandom.current().nextInt(100_000, 1_000_000) + "\"}";
	}

	private void assertError(HttpResponse<String> res, int status, String code) {
		assertThat(res.statusCode()).isEqualTo(status);
		assertThat(res.body()).contains("\"code\":\"" + code + "\"");
	}

	// 세션 쿠키를 직접 주고받음 (로그인 시 세션 ID가 바뀌면 새 쿠키로 교체)
	private HttpResponse<String> send(String method, String path, String json) throws Exception {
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
