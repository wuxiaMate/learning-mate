package com.wuxiamate.growth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

import com.wuxiamate.focus.dto.request.StartFocusSessionRequest;
import com.wuxiamate.focus.enums.SessionKind;
import com.wuxiamate.focus.enums.SessionPlace;
import com.wuxiamate.focus.service.FocusSessionService;
import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.growth.dao.UserGrowthDao;
import com.wuxiamate.growth.dto.UserGrowth;
import com.wuxiamate.growth.dto.response.SessionRewardResponse;
import com.wuxiamate.growth.enums.Realm;
import com.wuxiamate.growth.service.SessionRewardService;
import com.wuxiamate.user.dao.UserDao;
import com.wuxiamate.user.dto.User;
import com.wuxiamate.user.service.AccountPurgeService;

@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles({"local", "test"})
class SessionRewardTest {
	private static final String PREVIEW = "/api/growth/rewards/preview";
	private static final String PROMOTION_EXAMPLE = """
			{
			  "kind": "SECLUSION",
			  "focusSeconds": 3120,
			  "targetSeconds": 3000,
			  "focusRate": 82,
			  "currentInnerPower": 950,
			  "currentRealm": "SAMRYU"
			}
			""";
	private final HttpClient http = HttpClient.newHttpClient();
	private final List<User> users = new ArrayList<>();

	@LocalServerPort
	private int port;
	@Autowired
	private JdbcTemplate jdbc;
	@Autowired
	private UserDao userDao;
	@Autowired
	private UserGrowthDao userGrowthDao;
	@Autowired
	private FocusSessionService focusSessionService;
	@Autowired
	private SessionRewardService rewardService;
	@Autowired
	private AccountPurgeService purgeService;
	@Autowired
	private TransactionTemplate transaction;

	/** 1. 검증에 사용한 로그인 세션과 사용자를 삭제 */
	@AfterEach
	void cleanUp() {
		for (User user : users) {
			jdbc.update("DELETE FROM SPRING_SESSION WHERE principal_name = ?", user.getId().toString());
			purgeService.purge(user.getId());
		}
	}

	/** 1. 배율, 절사, 종료 사유별 지급량과 잔액을 실 DB에서 확인 */
	@ParameterizedTest
	@CsvSource({
		"SECLUSION, 3120, 684,  USER,            62, 1.20, true,  false,",
		"SECLUSION, 2400, 527,  USER,            40, 1.00, false, false,",
		"SECLUSION, 2400, 1292, USER,            20, 0.50, false, true,",
		"SECLUSION, 3000, 1500, PAUSE_TIMEOUT,   25, 0.50, true,  true,",
		"SECLUSION,  420, 180,  CONNECTION_LOST,  7, 1.00, false, false,",
		"BREATHING, 2400, 1600, USER,            40, 1.00, false, false,",
		"SECLUSION,  659,  0,   USER,            10, 1.00, false, false,",
		"BREATHING,   59,  0,   USER,             0, 1.00, false, false, BELOW_MIN_FOCUS",
		"SECLUSION,   60,  60,  USER,             0, 0.50, false, true,  BELOW_MIN_REWARD"
	})
	void 명세에_따라_보상을_판정한다(SessionKind kind, int focus, int away, String endReason, int amount,
			BigDecimal multiplier, boolean goalReached, boolean penalized, String reason) {
		User user = createUser();
		UUID sessionId = start(user, kind);
		finish(sessionId, focus, away, endReason);
		var result = rewardService.settle(user.getId(), sessionId);

		assertThat(result.amount()).isEqualTo(amount);
		assertThat(result.baseMinutes()).isEqualTo(focus / 60);
		assertThat(result.status().name()).isEqualTo(amount > 0 ? "GRANTED" : "NOT_ELIGIBLE");
		assertThat(result.multiplier()).isEqualByComparingTo(multiplier);
		assertThat(result.goalReached()).isEqualTo(goalReached);
		assertThat(result.penalized()).isEqualTo(penalized);
		assertThat(result.reasonCode() == null ? null : result.reasonCode().name()).isEqualTo(reason);
		assertThat(result.promotion()).isNull();
		assertThat(userGrowthDao.findById(user.getId()).orElseThrow().getInnerPower()).isEqualTo(amount);
		assertThat(count("inner_power_ledger", user)).isEqualTo(amount > 0 ? 1 : 0);
		assertThat(jdbc.queryForObject("""
				SELECT calc_input->>'$.endReason' FROM session_rewards WHERE session_id = ?
				""", String.class, sessionId.toString())).isEqualTo(endReason);
	}

	/** 1. 경계 도달 시 상승 정보를 저장하고 동시에 재시도해도 한 번만 지급 */
	@Test
	void 동시_정산과_재조회는_같은_경지_상승을_돌려준다() throws Exception {
		User user = createUser();
		UUID previous = start(user, SessionKind.BREATHING);
		finish(previous, 999 * 60, 0, "USER");
		assertThat(rewardService.settle(user.getId(), previous).promotion()).isNull();
		UUID promoted = start(user, SessionKind.BREATHING);
		finish(promoted, 60, 0, "USER");

		try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
			var startTogether = new CountDownLatch(1);
			Callable<SessionRewardResponse> settle = () -> {
				startTogether.await();
				return rewardService.settle(user.getId(), promoted);
			};
			var firstRequest = executor.submit(settle);
			var retry = executor.submit(settle);
			startTogether.countDown();
			var first = firstRequest.get(10, TimeUnit.SECONDS);
			assertThat(retry.get(10, TimeUnit.SECONDS)).isEqualTo(first);
			assertThat(first.promotion().realm()).isEqualTo(Realm.IRYU);
			assertThat(first.promotion().realmName()).isEqualTo("이류");
		}
		assertThat(rewardService.get(user.getId(), previous).promotion()).isNull();
		assertThat(rewardService.get(user.getId(), promoted).promotion().realm()).isEqualTo(Realm.IRYU);
		assertThat(userGrowthDao.findById(user.getId()).orElseThrow().getInnerPower()).isEqualTo(1000);
		assertThat(count("session_rewards", user)).isEqualTo(2);
		assertThat(count("inner_power_ledger", user)).isEqualTo(2);
		assertThat(jdbc.queryForObject("""
				SELECT l.created_at = f.ended_at
				FROM inner_power_ledger l
				JOIN session_rewards r ON r.id = l.session_reward_id
				JOIN focus_sessions f ON f.id = r.session_id
				WHERE f.id = ?
				""", Boolean.class, promoted.toString())).isTrue();
		purgeService.purge(user.getId());
		assertThat(count("session_rewards", user)).isZero();
		assertThat(count("inner_power_ledger", user)).isZero();
	}

	/** 1. 진행 중인 세션은 거부하고 바깥 출관 트랜잭션이 실패하면 정산까지 롤백 */
	@Test
	void 확정된_세션만_정산하고_출관_트랜잭션에_참여한다() {
		User user = createUser();
		UUID sessionId = start(user, SessionKind.BREATHING);
		assertThatThrownBy(() -> rewardService.settle(user.getId(), sessionId))
				.isInstanceOfSatisfying(BusinessException.class,
						error -> assertThat(error.code()).isEqualTo(ErrorCode.SESSION_REWARD_NOT_READY));
		transaction.executeWithoutResult(status -> {
			userDao.findByIdForUpdate(user.getId()).orElseThrow();
			finish(sessionId, 600, 0, "USER");
			assertThat(rewardService.settle(user.getId(), sessionId).amount()).isEqualTo(10);
			status.setRollbackOnly();
		});
		assertThat(count("session_rewards", user)).isZero();
		assertThat(count("inner_power_ledger", user)).isZero();
		assertThat(userGrowthDao.findById(user.getId()).orElseThrow().getInnerPower()).isZero();
	}

	/** 1. 종료 집계값 없는 폐기 수련의 미지급 사유를 저장하고 원장은 그대로 유지 */
	@Test
	void 폐기된_수련은_미지급으로_기록한다() {
		User user = createUser();
		UUID sessionId = start(user, SessionKind.SECLUSION);
		jdbc.update("UPDATE focus_sessions SET status = 'DISCARDED', ended_at = started_at WHERE id = ?",
				sessionId.toString());
		var result = rewardService.settle(user.getId(), sessionId);
		assertThat(result.amount()).isZero();
		assertThat(result.reasonCode().name()).isEqualTo("SESSION_DISCARDED");
		assertThat(rewardService.get(user.getId(), sessionId)).isEqualTo(result);
		assertThat(count("inner_power_ledger", user)).isZero();
	}

	/** 1. 모든 경지의 직전·도달 값을 확인하고 내공이 낮아져도 경지가 유지되는지 검증 */
	@Test
	void 경지_기준에_도달하면_상승하고_이전_경지로_내려가지_않는다() {
		long[] thresholds = {0, 1_000, 3_000, 8_000, 15_000, 30_000, 50_000, 80_000};
		Realm[] realms = Realm.values();
		assertThat(realms).hasSameSizeAs(thresholds);
		assertThat(Realm.SAMRYU.promote(0)).isEqualTo(Realm.SAMRYU);
		for (int i = 1; i < thresholds.length; i++) {
			assertThat(Realm.SAMRYU.promote(thresholds[i] - 1)).isEqualTo(realms[i - 1]);
			assertThat(Realm.SAMRYU.promote(thresholds[i])).isEqualTo(realms[i]);
			assertThat(realms[i].promote(0)).isEqualTo(realms[i]);
		}
	}

	/** 1. 미로그인은 401, 타인 및 보상 미확정은 404, 본인 보상은 200 */
	@Test
	void 조회_API는_본인의_저장된_보상만_반환한다() throws Exception {
		User owner = createUser();
		User other = createUser();
		UUID sessionId = start(owner, SessionKind.BREATHING);
		String path = "/api/sessions/" + sessionId + "/reward";
		String ownerCookie = login(owner);
		assertThat(get(path, null).statusCode()).isEqualTo(401);
		assertThat(get(path, ownerCookie).statusCode()).isEqualTo(404);
		finish(sessionId, 120, 0, "USER");
		assertThatThrownBy(() -> rewardService.settle(other.getId(), sessionId))
				.isInstanceOfSatisfying(BusinessException.class,
						error -> assertThat(error.code()).isEqualTo(ErrorCode.SESSION_NOT_FOUND));
		rewardService.settle(owner.getId(), sessionId);

		assertThat(get(path, login(other)).statusCode()).isEqualTo(404);
		var response = get(path, ownerCookie);
		assertThat(response.statusCode()).isEqualTo(200);
		assertThat(response.body()).contains(sessionId.toString(), "\"amount\":2", "\"status\":\"GRANTED\"");
	}

	/** 1. 수련이 없는 계정도 요청값으로 보상과 경지 상승을 계산하며 저장은 발생하지 않음 */
	@Test
	void 미리보기는_수련이나_성장_행_없이_내공과_경지를_계산한다() throws Exception {
		assertThat(post(PREVIEW, PROMOTION_EXAMPLE, null).statusCode()).isEqualTo(401);
		User user = createUser();
		jdbc.update("DELETE FROM user_growth WHERE user_id = ?", user.getId().toString());
		String cookie = login(user);

		var response = post(PREVIEW, PROMOTION_EXAMPLE, cookie);
		assertThat(response.statusCode()).isEqualTo(200);
		assertThat(response.body()).contains("\"amount\":62", "\"multiplier\":1.20", "\"goalReached\":true",
				"\"projectedInnerPower\":1012", "\"projectedRealm\":\"IRYU\"", "\"promoted\":true");
		assertThat(post(PREVIEW, PROMOTION_EXAMPLE, cookie).body()).isEqualTo(response.body());
		assertThat(count("focus_sessions", user)).isZero();
		assertThat(count("session_rewards", user)).isZero();
		assertThat(count("inner_power_ledger", user)).isZero();
		assertThat(userGrowthDao.findById(user.getId())).isEmpty();
	}

	/** 1. 기본·보너스 경계와 미지급을 계산하고 실제 잔액을 바꾸지 않음 */
	@Test
	void 미리보기는_목표_달성보다_집중률_패널티를_우선한다() throws Exception {
		User user = createUser();
		String cookie = login(user);
		var penalized = post(PREVIEW, PROMOTION_EXAMPLE.replace("\"focusRate\": 82", "\"focusRate\": 65"), cookie);
		assertThat(penalized.statusCode()).isEqualTo(200);
		assertThat(penalized.body()).contains("\"amount\":26", "\"multiplier\":0.50", "\"goalReached\":true",
				"\"penalized\":true", "\"projectedRealm\":\"SAMRYU\"", "\"promoted\":false");

		var shortFocus = post(PREVIEW, """
				{"kind":"BREATHING","focusSeconds":59,"currentInnerPower":0,"currentRealm":"IRYU"}
				""", cookie);
		assertThat(shortFocus.statusCode()).isEqualTo(200);
		assertThat(shortFocus.body()).contains("\"amount\":0", "\"reasonCode\":\"BELOW_MIN_FOCUS\"",
				"\"projectedRealm\":\"IRYU\"", "\"promoted\":false");
		assertThat(userGrowthDao.findById(user.getId()).orElseThrow().getInnerPower()).isZero();
	}

	/** 1. 집중률 누락, 운기 목표 입력, 누적 내공 범위 초과를 400으로 반환 */
	@Test
	void 미리보기는_잘못된_수련_입력을_거부한다() throws Exception {
		String cookie = login(createUser());
		var invalidRequests = List.of(
				PROMOTION_EXAMPLE.replace("\"focusRate\": 82,", ""),
				PROMOTION_EXAMPLE.replace("\"focusRate\": 82", "\"focusRate\": 101"),
				PROMOTION_EXAMPLE.replace("SECLUSION", "BREATHING"),
				PROMOTION_EXAMPLE.replace("\"currentInnerPower\": 950", "\"currentInnerPower\": " + Long.MAX_VALUE));
		for (String request : invalidRequests) {
			var response = post(PREVIEW, request, cookie);
			assertThat(response.statusCode()).isEqualTo(400);
			assertThat(response.body()).contains("VALIDATION_FAILED");
		}
	}

	private User createUser() {
		Instant now = Instant.now();
		User user = User.signUp("성장" + UUID.randomUUID().toString().substring(0, 8), User.Sect.HWASAN, now);
		userDao.insert(user);
		userGrowthDao.insert(UserGrowth.start(user.getId(), now));
		users.add(user);
		return user;
	}

	private UUID start(User user, SessionKind kind) {
		boolean seclusion = kind == SessionKind.SECLUSION;
		var request = new StartFocusSessionRequest(UUID.randomUUID(), UUID.randomUUID(), kind, "성장 검증",
				seclusion ? 3000 : null, seclusion ? SessionPlace.CAVE : SessionPlace.YARD,
				Instant.now().minusSeconds(90_000).atOffset(ZoneOffset.UTC), null, null, null, null, null);
		return focusSessionService.start(user.getId(), request).session().getId();
	}

	private void finish(UUID sessionId, int focus, int away, String endReason) {
		jdbc.update("""
				UPDATE focus_sessions
				SET status = 'ENDED', ended_at = TIMESTAMPADD(SECOND, ?, started_at),
				    focus_seconds = ?, away_seconds = ?, unknown_seconds = 0, calc_version = 1, end_reason = ?
				WHERE id = ?
				""", focus + away, focus, away, endReason, sessionId.toString());
	}

	private int count(String table, User user) {
		return jdbc.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE user_id = ?",
				Integer.class, user.getId().toString());
	}

	private String login(User user) throws Exception {
		var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/dev/login"))
				.header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString("{\"nickname\":\"" + user.getNickname() + "\"}"))
				.build();
		var response = http.send(request, HttpResponse.BodyHandlers.ofString());
		assertThat(response.statusCode()).isEqualTo(200);
		return response.headers().firstValue("Set-Cookie").orElseThrow().split(";", 2)[0];
	}

	private HttpResponse<String> get(String path, String cookie) throws Exception {
		var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
		if (cookie != null) {
			request.header("Cookie", cookie);
		}
		return http.send(request.GET().build(), HttpResponse.BodyHandlers.ofString());
	}

	/** 1. 테스트 서버에 로그인 쿠키와 미리보기 입력을 전송 */
	private HttpResponse<String> post(String path, String body, String cookie) throws Exception {
		var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
				.header("Content-Type", "application/json");
		if (cookie != null) {
			request.header("Cookie", cookie);
		}
		return http.send(request.POST(HttpRequest.BodyPublishers.ofString(body)).build(),
				HttpResponse.BodyHandlers.ofString());
	}
}
