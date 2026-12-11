package com.wuxiamate.focus;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.wuxiamate.focus.dao.SessionEventDao;
import com.wuxiamate.focus.dto.SessionEvent;
import com.wuxiamate.focus.enums.EventReason;
import com.wuxiamate.focus.enums.EventSource;
import com.wuxiamate.focus.enums.EventType;
import com.wuxiamate.focus.service.SessionAutoEndJob;
import com.wuxiamate.focus.service.SessionEndService;
import com.wuxiamate.focus.service.SessionResultService;
import com.wuxiamate.user.dao.UserDao;
import com.wuxiamate.user.dto.User;
import com.wuxiamate.user.service.AccountPurgeService;

import net.javacrumbs.shedlock.core.LockConfiguration;
import net.javacrumbs.shedlock.core.LockProvider;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles({"local", "test"})
class SessionEventApiTest {
	private final HttpClient http = HttpClient.newHttpClient();
	private final JsonMapper json = JsonMapper.builder().build();
	private final List<User> users = new ArrayList<>();

	@LocalServerPort
	private int port;
	@Autowired
	private UserDao userDao;
	@Autowired
	private SessionEventDao eventDao;
	@Autowired
	private JdbcTemplate jdbc;
	@Autowired
	private SessionResultService resultService;
	@Autowired
	private SessionAutoEndJob autoEndJob;
	@Autowired
	private LockProvider lockProvider;
	@Autowired
	private SessionEndService sessionEndService;
	@Autowired
	private PlatformTransactionManager transactions;
	@Autowired
	private AccountPurgeService purgeService;

	private record Admission(String cookie, String device, UUID id, Instant startedAt) {
		String path() {
			return "/api/sessions/" + id + "/events";
		}
	}

	@AfterEach
	void cleanup() {
		users.forEach(user -> purgeService.purge(user.getId()));
	}

	@Test
	void 같은_이벤트는_한번만_저장하고_빈_묶음은_이벤트를_만들지_않는다() throws Exception {
		var admission = enter();
		var pause = event("PAUSE", "USER", null, admission.startedAt().plusSeconds(20));
		var focus = event("FOCUS", "USER", null, admission.startedAt().plusSeconds(30));
		var response = post(admission.path(), admission.cookie(), batch(admission.device(), pause, focus, pause));
		assertThat(response.statusCode()).isEqualTo(200);
		assertThat(json.readTree(response.body()).path("data").path("currentState").asString()).isEqualTo("FOCUS");
		assertThat(post(admission.path(), admission.cookie(), batch(admission.device(), pause, focus)).statusCode())
				.isEqualTo(200);

		jdbc.update("UPDATE focus_sessions SET last_seen_at = started_at WHERE id = ?", admission.id().toString());
		var heartbeat = post(admission.path(), admission.cookie(), batch(admission.device()));
		assertThat(heartbeat.statusCode()).isEqualTo(200);
		var seen = Instant.parse(json.readTree(heartbeat.body()).path("data").path("lastSeenAt").asString());
		assertThat(seen).isAfter(admission.startedAt());
		var stored = eventDao.findAllBySessionIdOrderBySeqAsc(admission.id());
		assertThat(stored).extracting(SessionEvent::getType)
				.containsExactly(EventType.START, EventType.PAUSE, EventType.FOCUS);
		assertThat(stored).extracting(SessionEvent::getSeq).containsExactly(1, 2, 3);
	}

	@Test
	void 시각이_역순이거나_미래면_묶음_전체를_거절한다() throws Exception {
		var admission = enter();
		var pause = event("PAUSE", "USER", null, admission.startedAt().plusSeconds(30));
		var earlier = event("FOCUS", "USER", null, admission.startedAt().plusSeconds(29));
		assertError(post(admission.path(), admission.cookie(), batch(admission.device(), pause, earlier)),
				400, "INVALID_EVENT_TIME");
		var future = event("PAUSE", "USER", null, Instant.now().plusSeconds(90));
		assertError(post(admission.path(), admission.cookie(), batch(admission.device(), future)),
				400, "INVALID_EVENT_TIME");
		var noReason = event("UNKNOWN", "AI", null, admission.startedAt().plusSeconds(10));
		assertError(post(admission.path(), admission.cookie(), batch(admission.device(), noReason)),
				400, "VALIDATION_FAILED");
		assertThat(eventDao.findAllBySessionIdOrderBySeqAsc(admission.id())).hasSize(1);
	}

	@Test
	void 계정과_기기를_검사하고_종료된_세션에서는_신규_이벤트를_거절한다() throws Exception {
		var admission = enter();
		assertError(post(admission.path(), null, batch(admission.device())), 401, "UNAUTHENTICATED");
		assertError(post(admission.path(), createLogin(), batch(admission.device())), 404, "SESSION_NOT_FOUND");
		assertError(post(admission.path(), admission.cookie(), batch(UUID.randomUUID().toString())),
				409, "SESSION_ON_OTHER_DEVICE");
		var pause = event("PAUSE", "SYSTEM", "HIDDEN", admission.startedAt().plusSeconds(30));
		assertThat(post(admission.path(), admission.cookie(), batch(admission.device(), pause)).statusCode())
				.isEqualTo(200);
		jdbc.update("UPDATE focus_sessions SET status='ENDED', ended_at=state_changed_at, focus_seconds=0,"
				+ " end_reason='USER', calc_version=1 WHERE id=?", admission.id().toString());
		assertThat(post(admission.path(), admission.cookie(), batch(admission.device(), pause)).statusCode())
				.isEqualTo(200);
		assertError(post(admission.path(), admission.cookie(), batch(admission.device(),
				event("FOCUS", "USER", null, admission.startedAt().plusSeconds(50)))),
				409, "SESSION_ALREADY_ENDED");
		assertThat(eventDao.findAllBySessionIdOrderBySeqAsc(admission.id())).hasSize(2);
	}

	@Test
	void 두_분을_초과한_연결_공백은_서버_일시정지를_남긴다() throws Exception {
		var admission = enter(180);
		jdbc.update("""
				UPDATE focus_sessions SET last_seen_at = TIMESTAMPADD(SECOND, 54, started_at)
				WHERE id = ?
				""", admission.id().toString());
		var heartbeat = post(admission.path(), admission.cookie(), batch(admission.device()));
		assertThat(heartbeat.statusCode()).isEqualTo(200);
		assertThat(json.readTree(heartbeat.body()).path("data").path("currentState").asString()).isEqualTo("PAUSED");
		assertThat(post(admission.path(), admission.cookie(), batch(admission.device())).statusCode()).isEqualTo(200);
		var stored = eventDao.findAllBySessionIdOrderBySeqAsc(admission.id());
		assertThat(stored).extracting(SessionEvent::getType).containsExactly(EventType.START, EventType.PAUSE);
		assertThat(stored.getLast().getReason()).isEqualTo(EventReason.CONNECTION_GAP);
		assertThat(stored.getLast().getOccurredAt()).isEqualTo(admission.startedAt().plusSeconds(54));
	}

	@Test
	void 진행_중_조회는_공백을_잘라_순공만_반환하고_결과를_저장하지_않는다() throws Exception {
		var admission = enter(240);
		jdbc.update("UPDATE focus_sessions SET last_seen_at = TIMESTAMPADD(SECOND, 75, started_at) WHERE id = ?",
				admission.id().toString());
		String path = "/api/sessions/active?clientDeviceId=" + admission.device();
		var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
				.header("Cookie", admission.cookie()).GET().build();
		var response = http.send(request, HttpResponse.BodyHandlers.ofString());
		assertThat(response.statusCode()).isEqualTo(200);
		assertThat(json.readTree(response.body()).path("data").path("focusSecondsSoFar").asInt()).isEqualTo(75);
		assertThat(jdbc.queryForObject("SELECT focus_seconds FROM focus_sessions WHERE id = ?",
				Integer.class, admission.id().toString())).isNull();
		assertThat(eventDao.findAllBySessionIdOrderBySeqAsc(admission.id())).hasSize(1);

		assertThat(post(admission.path(), admission.cookie(), batch(admission.device())).statusCode()).isEqualTo(200);
		var afterHeartbeat = http.send(request, HttpResponse.BodyHandlers.ofString());
		assertThat(json.readTree(afterHeartbeat.body()).path("data").path("focusSecondsSoFar").asInt()).isEqualTo(75);
	}

	@Test
	void 계산한_구간과_합계와_버전을_같은_트랜잭션에서_다시_만든다() throws Exception {
		var admission = enter();
		var start = admission.startedAt();
		var eventBatch = batch(admission.device(),
				event("AWAY", "AI", null, start.plusSeconds(10)),
				event("FOCUS", "AI", null, start.plusSeconds(20)),
				event("UNKNOWN", "AI", "OCCLUDED", start.plusSeconds(30)),
				event("PAUSE", "USER", null, start.plusSeconds(35)),
				event("FOCUS", "USER", null, start.plusSeconds(40)));
		assertThat(post(admission.path(), admission.cookie(), eventBatch).statusCode()).isEqualTo(200);

		String id = admission.id().toString();
		for (int attempt = 0; attempt < 2; attempt++) {
			new TransactionTemplate(transactions).executeWithoutResult(status -> {
				jdbc.queryForObject("SELECT id FROM focus_sessions WHERE id = ? FOR UPDATE", String.class, id);
				resultService.saveResult(admission.id(), start.plusSeconds(60));
			});
		}

		var row = jdbc.queryForMap("""
				SELECT focus_seconds, away_seconds, unknown_seconds, paused_seconds,
					away_count, calc_version, focus_rate, calculated_at
				FROM focus_sessions WHERE id = ?
				""", id);
		assertThat(((Number) row.get("focus_seconds")).intValue()).isEqualTo(40);
		assertThat(((Number) row.get("away_seconds")).intValue()).isEqualTo(10);
		assertThat(((Number) row.get("unknown_seconds")).intValue()).isEqualTo(5);
		assertThat(((Number) row.get("paused_seconds")).intValue()).isEqualTo(5);
		assertThat(((Number) row.get("away_count")).intValue()).isEqualTo(1);
		assertThat(((Number) row.get("calc_version")).intValue()).isEqualTo(1);
		assertThat(((Number) row.get("focus_rate")).intValue()).isEqualTo(72);
		assertThat(row.get("calculated_at")).isNotNull();
		assertThat(jdbc.queryForList("SELECT seconds FROM focus_segments WHERE session_id = ? ORDER BY seq",
				Integer.class, id)).containsExactly(10, 10, 10, 5, 5, 20);
		assertThat(eventDao.findAllBySessionIdOrderBySeqAsc(admission.id())).hasSize(6);
	}

	@Test
	void 출관을_동시에_재시도해도_END와_결과_저장은_한번이고_다시_입관할_수_있다() throws Exception {
		var admission = enter(180);
		var start = admission.startedAt();
		assertThat(post(admission.path(), admission.cookie(), batch(admission.device(),
				event("PAUSE", "USER", null, start.plusSeconds(30)),
				event("FOCUS", "USER", null, start.plusSeconds(50)))).statusCode()).isEqualTo(200);
		String path = endPath(admission);
		var body = endBody(admission.device(), start.plusSeconds(150));
		HttpResponse<String> closed;
		try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
			var startTogether = new CountDownLatch(1);
			Callable<HttpResponse<String>> endRequest = () -> {
				startTogether.await();
				return post(path, admission.cookie(), body);
			};
			var first = executor.submit(endRequest);
			var second = executor.submit(endRequest);
			startTogether.countDown();
			closed = first.get(10, TimeUnit.SECONDS);
			var retried = second.get(10, TimeUnit.SECONDS);
			assertThat(retried.body()).isEqualTo(closed.body());
			assertThat(retried.statusCode()).isEqualTo(200);
		}
		assertThat(closed.statusCode()).isEqualTo(200);
		var data = json.readTree(closed.body()).path("data");
		assertThat(data.path("focusSeconds").asInt()).isEqualTo(130);
		assertThat(data.path("pausedSeconds").asInt()).isEqualTo(20);
		assertThat(data.path("status").asString()).isEqualTo("ENDED");
		assertThat(data.path("endReason").asString()).isEqualTo("USER");
		var reward = data.path("reward");
		assertThat(reward.path("status").asString()).isEqualTo("GRANTED");
		assertThat(reward.path("amount").asInt()).isEqualTo(2);
		assertThat(post(path, admission.cookie(), body).body()).isEqualTo(closed.body());
		var savedRewardRequest = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port
				+ "/api/sessions/" + admission.id() + "/reward"))
				.header("Cookie", admission.cookie()).GET().build();
		var savedReward = http.send(savedRewardRequest, HttpResponse.BodyHandlers.ofString());
		assertThat(savedReward.statusCode()).isEqualTo(200);
		assertThat(json.readTree(savedReward.body()).path("data")).isEqualTo(reward);
		assertRewardStorage(admission.id(), 2);
		assertThat(post(path, admission.cookie(), endBody(admission.device(), start.plusSeconds(151))).body())
				.isEqualTo(closed.body());
		assertThat(eventDao.findAllBySessionIdOrderBySeqAsc(admission.id())).extracting(SessionEvent::getType)
				.containsExactly(EventType.START, EventType.PAUSE, EventType.FOCUS, EventType.END);
		assertThat(jdbc.queryForList("SELECT seconds FROM focus_segments WHERE session_id = ? ORDER BY seq",
				Integer.class, admission.id().toString())).containsExactly(30, 20, 100);
		assertThat(jdbc.queryForObject("SELECT version FROM focus_sessions WHERE id = ?", Integer.class,
				admission.id().toString())).isEqualTo(1);
		var next = startSession(admission.cookie(), admission.device(), Instant.now());
		assertThat(next.statusCode()).isEqualTo(201);
		assertThat(json.readTree(next.body()).path("data").path("roundNo").asInt()).isEqualTo(2);
	}


	@Test
	void 폐관_목표를_달성하면_확정된_집중률로_보너스를_정산한다() throws Exception {
		String cookie = createLogin();
		String device = UUID.randomUUID().toString();
		Instant start = Instant.now().minusSeconds(330).truncatedTo(ChronoUnit.SECONDS);
		var created = post("/api/sessions", cookie, Map.of("clientKey", UUID.randomUUID().toString(),
				"clientDeviceId", device, "kind", "SECLUSION", "title", "폐관 보상 검증",
				"placeCode", "CAVE", "targetSeconds", 300, "startedAt", start.toString()));
		assertThat(created.statusCode()).isEqualTo(201);
		var id = UUID.fromString(json.readTree(created.body()).at("/data/id").asString());
		var ended = post("/api/sessions/" + id + "/end", cookie, endBody(device, start.plusSeconds(300)));
		assertThat(ended.statusCode()).isEqualTo(200);
		var reward = json.readTree(ended.body()).at("/data/reward");
		assertThat(reward.path("amount").asInt()).isEqualTo(6);
		assertThat(reward.path("goalReached").asBoolean()).isTrue();
		assertRewardStorage(id, 6);
	}

	private void assertRewardStorage(UUID id, long amount) {
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM session_rewards WHERE session_id = ?",
				Integer.class, id.toString())).isEqualTo(1);
		assertThat(jdbc.queryForObject("""
				SELECT COUNT(*) FROM inner_power_ledger l JOIN session_rewards r ON l.session_reward_id = r.id
				WHERE r.session_id = ?
				""", Integer.class, id.toString())).isEqualTo(amount > 0 ? 1 : 0);
		assertThat(jdbc.queryForObject("""
				SELECT COALESCE(g.inner_power, 0) FROM focus_sessions f
				LEFT JOIN user_growth g ON g.user_id = f.user_id WHERE f.id = ?
				""", Long.class, id.toString())).isEqualTo(amount);
	}

	@Test
	void 한_초_미만은_구간_경계를_넘어도_폐기하고_같은_결과를_반환한다() throws Exception {
		String cookie = createLogin();
		String device = UUID.randomUUID().toString();
		Instant start = Instant.now().minusSeconds(3).truncatedTo(ChronoUnit.SECONDS).plusMillis(900);
		var created = startSession(cookie, device, start);
		assertThat(created.statusCode()).isEqualTo(201);
		String id = json.readTree(created.body()).path("data").path("id").asString();
		String path = "/api/sessions/" + id + "/end";
		var response = post(path, cookie, endBody(device, start.plusMillis(200)));
		assertThat(response.statusCode()).isEqualTo(200);
		var data = json.readTree(response.body()).path("data");
		assertThat(data.path("status").asString()).isEqualTo("DISCARDED");
		assertThat(data.at("/reward/status").asString()).isEqualTo("NOT_ELIGIBLE");
		assertThat(data.at("/reward/reasonCode").asString()).isEqualTo("SESSION_DISCARDED");
		assertRewardStorage(UUID.fromString(id), 0);
		assertThat(data.path("focusSeconds").asInt()).isZero();
		assertThat(jdbc.queryForObject("SELECT count(*) FROM focus_segments WHERE session_id = ?", Integer.class, id))
				.isZero();
		assertThat(post(path, cookie, endBody(device, start.plusSeconds(1))).body())
				.isEqualTo(response.body());
	}

	@Test
	void 소유자와_종료_시각을_검증하고_수동_출관_전_공백을_제외한다() throws Exception {
		var admission = enter(240);
		var start = admission.startedAt();
		String path = endPath(admission);
		var body = endBody(admission.device(), start.plusSeconds(215));
		assertError(post(path, null, body), 401, "UNAUTHENTICATED");
		assertError(post(path, createLogin(), body), 404, "SESSION_NOT_FOUND");
		assertError(post(path, admission.cookie(), endBody(admission.device(), start.minusSeconds(1))),
				400, "INVALID_EVENT_TIME");
		assertError(post(path, admission.cookie(), endBody(admission.device(), Instant.now().plusSeconds(90))),
				400, "INVALID_EVENT_TIME");
		assertThat(eventDao.findAllBySessionIdOrderBySeqAsc(admission.id())).hasSize(1);

		jdbc.update("UPDATE focus_sessions SET last_seen_at = TIMESTAMPADD(SECOND, 75, started_at) WHERE id = ?",
				admission.id().toString());
		var response = post(path, admission.cookie(), body);
		assertThat(response.statusCode()).isEqualTo(200);
		var data = json.readTree(response.body()).path("data");
		assertThat(data.path("focusSeconds").asInt()).isEqualTo(75);
		assertThat(data.path("pausedSeconds").asInt()).isEqualTo(140);
		var stored = eventDao.findAllBySessionIdOrderBySeqAsc(admission.id());
		assertThat(stored).extracting(SessionEvent::getType).containsExactly(EventType.START, EventType.PAUSE, EventType.END);
		assertThat(stored.get(1).getReason()).isEqualTo(EventReason.CONNECTION_GAP);
	}

	@Test
	void 일반_출관은_시작_기기에서만_되고_다른_기기_출관은_지정된_수련만_종료한다() throws Exception {
		var admission = enter();
		String device = UUID.randomUUID().toString();
		String path = endPath(admission);
		String remotePath = path + "-from-other-device";
		var remoteBody = Map.of("clientDeviceId", device);

		assertError(post(path, admission.cookie(), Map.of("endedAt", admission.startedAt().toString())),
				400, "VALIDATION_FAILED");
		assertError(post(path, admission.cookie(), endBody(device, admission.startedAt().plusSeconds(5))),
				409, "SESSION_ON_OTHER_DEVICE");
		assertError(post(remotePath, createLogin(), remoteBody), 404, "SESSION_NOT_FOUND");
		assertError(post(remotePath, admission.cookie(), Map.of("clientDeviceId", admission.device())),
				400, "VALIDATION_FAILED");
		assertThat(eventDao.findAllBySessionIdOrderBySeqAsc(admission.id()))
				.extracting(SessionEvent::getType).containsExactly(EventType.START);

		var activeRequest = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port
				+ "/api/sessions/active?clientDeviceId=" + device))
				.header("Cookie", admission.cookie()).GET().build();
		var conflict = http.send(activeRequest, HttpResponse.BodyHandlers.ofString());
		assertError(conflict, 409, "SESSION_ON_OTHER_DEVICE");
		assertThat(json.readTree(conflict.body()).at("/error/details/sessionId").asString())
				.isEqualTo(admission.id().toString());

		var ended = post(remotePath, admission.cookie(), remoteBody);
		assertThat(ended.statusCode()).isEqualTo(200);
		assertThat(json.readTree(ended.body()).at("/data/status").asString()).isEqualTo("ENDED");
		assertThat(startSession(admission.cookie(), device, Instant.now()).statusCode()).isEqualTo(201);
		var replay = post(remotePath, admission.cookie(), remoteBody);
		assertThat(replay.statusCode()).isEqualTo(200);
		assertThat(replay.body()).isEqualTo(ended.body());
		assertThat(post(path, admission.cookie(), endBody(admission.device(), Instant.now())).body())
				.isEqualTo(ended.body());
		assertError(post(path, admission.cookie(), endBody(device, Instant.now())), 409, "SESSION_ON_OTHER_DEVICE");
		assertThat(http.send(activeRequest, HttpResponse.BodyHandlers.ofString()).statusCode()).isEqualTo(200);
		assertThat(eventDao.findAllBySessionIdOrderBySeqAsc(admission.id()))
				.extracting(SessionEvent::getType).containsExactly(EventType.START, EventType.END);
	}

	@Test
	void 자동_종료는_사유별_종료_시각을_쓰고_다시_실행해도_한_번만_정산한다() throws Exception {
		var paused = enter(3900);
		Instant pauseStarted = paused.startedAt().plusSeconds(180);
		assertThat(post(paused.path(), paused.cookie(),
				batch(paused.device(), event("PAUSE", "USER", null, pauseStarted))).statusCode()).isEqualTo(200);
		var disconnected = enter(3900);
		Instant lastSeen = disconnected.startedAt().plusSeconds(120);
		setLastSeen(disconnected, lastSeen);

		var lock = lockProvider.lock(new LockConfiguration(Instant.now(), "focus-session-auto-end",
				Duration.ofMinutes(1), Duration.ZERO)).orElseThrow();
		try {
			autoEndJob.run();
			assertThat(jdbc.queryForObject("SELECT status FROM focus_sessions WHERE id = ?", String.class,
					paused.id().toString())).isEqualTo("ACTIVE");
		} finally {
			lock.unlock();
		}
		autoEndJob.run();
		autoEndJob.run();

		assertAutoEnd(paused, pauseStarted, "PAUSE_TIMEOUT", 180);
		assertAutoEnd(disconnected, lastSeen, "CONNECTION_LOST", 120);
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM shedlock WHERE name = 'focus-session-auto-end'",
				Integer.class)).isEqualTo(1);
	}

	@Test
	void 자동_종료는_한_시간_경계와_조회_후_재개된_세션을_다시_확인한다() throws Exception {
		var stillActive = enter(3930);
		Instant lastSeen = stillActive.startedAt().plusSeconds(300);
		setLastSeen(stillActive, lastSeen);
		UUID user = sessionOwner(stillActive);
		sessionEndService.endExpired(user, stillActive.id(), lastSeen);
		var snapshot = jdbc.queryForObject("SELECT status FROM focus_sessions WHERE id = ?", String.class,
				stillActive.id().toString());
		assertThat(snapshot).isEqualTo("ACTIVE");

		Instant staleCutoff = lastSeen.plusSeconds(1);
		assertThat(post(stillActive.path(), stillActive.cookie(),
				batch(stillActive.device(), event("FOCUS", "USER", null, Instant.now()))).statusCode()).isEqualTo(200);
		sessionEndService.endExpired(user, stillActive.id(), staleCutoff);
		assertThat(jdbc.queryForObject("SELECT status FROM focus_sessions WHERE id = ?", String.class,
				stillActive.id().toString())).isEqualTo("ACTIVE");
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM session_rewards WHERE session_id = ?",
				Integer.class, stillActive.id().toString())).isZero();
	}

	@Test
	void 수동_출관과_자동_종료가_겹쳐도_END와_보상은_한_건이다() throws Exception {
		var admission = enter(3900);
		setLastSeen(admission, admission.startedAt().plusSeconds(180));
		UUID user = sessionOwner(admission);
		var startTogether = new CountDownLatch(1);
		try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
			var automatic = executor.submit(() -> {
				startTogether.await();
				sessionEndService.endExpired(user, admission.id(), Instant.now().minusSeconds(3600));
				return null;
			});
			var manual = executor.submit(() -> {
				startTogether.await();
				return post(endPath(admission), admission.cookie(),
						endBody(admission.device(), admission.startedAt().plusSeconds(240)));
			});
			startTogether.countDown();
			automatic.get(10, TimeUnit.SECONDS);
			var response = manual.get(10, TimeUnit.SECONDS);
			assertThat(response.statusCode()).isEqualTo(200);
			var data = json.readTree(response.body()).path("data");
			var reason = data.path("endReason").asString();
			assertThat(reason).isIn("USER", "CONNECTION_LOST");
			int minutes = "USER".equals(reason) ? 4 : 3;
			assertThat(data.at("/reward/amount").asInt()).isEqualTo(minutes);
			assertRewardStorage(admission.id(), minutes);
		}
		assertThat(eventDao.findAllBySessionIdOrderBySeqAsc(admission.id())).extracting(SessionEvent::getType)
				.containsExactly(EventType.START, EventType.END);
	}

	private void setLastSeen(Admission admission, Instant lastSeenAt) {
		jdbc.update("UPDATE focus_sessions SET last_seen_at = TIMESTAMPADD(MICROSECOND, ?, started_at) WHERE id = ?",
				ChronoUnit.MICROS.between(admission.startedAt(), lastSeenAt), admission.id().toString());
	}

	private UUID sessionOwner(Admission admission) {
		return UUID.fromString(jdbc.queryForObject("SELECT user_id FROM focus_sessions WHERE id = ?",
				String.class, admission.id().toString()));
	}

	private void assertAutoEnd(Admission admission, Instant endedAt, String reason, int focusSeconds) throws Exception {
		String id = admission.id().toString();
		var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port
				+ "/api/sessions/" + id + "/recovery-result"))
				.header("Cookie", admission.cookie()).GET().build();
		var response = http.send(request, HttpResponse.BodyHandlers.ofString());
		assertThat(response.statusCode()).isEqualTo(200);
		var result = json.readTree(response.body()).path("data");
		assertThat(result.path("endReason").asString()).isEqualTo(reason);
		assertThat(Instant.parse(result.path("endedAt").asString())).isEqualTo(endedAt);
		assertThat(result.path("focusSeconds").asInt()).isEqualTo(focusSeconds);
		var endEvents = eventDao.findAllBySessionIdOrderBySeqAsc(admission.id()).stream()
				.filter(event -> event.getType() == EventType.END).toList();
		assertThat(endEvents).singleElement().satisfies(event -> {
			assertThat(event.getOccurredAt()).isEqualTo(endedAt);
			assertThat(event.getSource()).isEqualTo(EventSource.SYSTEM);
		});
		assertThat(jdbc.queryForObject("SELECT version FROM focus_sessions WHERE id = ?", Integer.class, id)).isEqualTo(1);
		assertRewardStorage(admission.id(), focusSeconds / 60);
	}

	@Test
	void 출관이_자정을_넘겨_계획을_밀고_재시도에도_같은_이동_건수를_돌려준다() throws Exception {
		String cookie = createLogin();
		String device = UUID.randomUUID().toString();
		Instant start = Instant.parse("2026-12-10T14:56:00Z");
		var created = startSession(cookie, device, start);
		assertThat(created.statusCode()).isEqualTo(201);
		UUID id = UUID.fromString(json.readTree(created.body()).at("/data/id").asString());
		var admission = new Admission(cookie, device, id, start);
		UUID linked = insertPlan(admission, 0, 60);
		UUID overlapping = insertPlan(admission, 60, 180);
		UUID chained = insertPlan(admission, 300, 420);
		jdbc.update("UPDATE focus_sessions SET plan_id = ? WHERE id = ?", linked.toString(), id.toString());

		var body = endBody(device, start.plusSeconds(240));
		var response = post(endPath(admission), cookie, body);
		assertThat(response.statusCode()).isEqualTo(200);
		assertThat(json.readTree(response.body()).at("/data/pushedPlanCount").asInt()).isEqualTo(2);
		assertThat(post(endPath(admission), cookie, body).body()).isEqualTo(response.body());
		assertThat(jdbc.queryForObject("SELECT pushed_by_session_id FROM plans WHERE id = ?", String.class,
				linked.toString())).isNull();
		assertThat(jdbc.queryForObject("""
				SELECT TIMESTAMPDIFF(SECOND, f.started_at, p.starts_at)
				FROM plans p JOIN focus_sessions f ON f.id = p.pushed_by_session_id WHERE p.id = ?
				""", Integer.class, overlapping.toString())).isEqualTo(240);
		assertThat(jdbc.queryForObject("""
				SELECT TIMESTAMPDIFF(SECOND, f.started_at, p.starts_at)
				FROM plans p JOIN focus_sessions f ON f.id = p.pushed_by_session_id WHERE p.id = ?
				""", Integer.class, chained.toString())).isEqualTo(360);
		var next = send("GET", "/api/plans/next?after=" + start.plusSeconds(240), cookie, null);
		assertThat(next.statusCode()).isEqualTo(200);
		assertThat(json.readTree(next.body()).at("/data/id").asString()).isEqualTo(overlapping.toString());
	}

	@Test
	void 수련_환경을_종류별로_저장하고_오래된_버전으로는_덮어쓸_수_없다() throws Exception {
		String cookie = createLogin();
		String url = "/api/users/me/training-setup/";
		var seclusion = Map.of("minutes", 40, "place", "CAVE", "track", "WIND", "volume", 25,
				"skyTime", "TARGET", "incense", true, "version", 0);
		assertThat(send("PUT", url + "SECLUSION", cookie, seclusion).statusCode()).isEqualTo(200);
		var breathing = Map.of("place", "PLUM", "track", "RAIN", "volume", 35,
				"skyTime", "CLOCK", "incense", false, "version", 1);
		assertThat(send("PUT", url + "BREATHING", cookie, breathing).statusCode()).isEqualTo(200);
		assertError(send("PUT", url + "SECLUSION", cookie, seclusion), 409, "CONCURRENT_MODIFICATION");
		var result = json.readTree(send("GET", url + "SECLUSION", cookie, null).body());
		assertThat(result.at("/data/setup/minutes").asInt()).isEqualTo(40);
		assertThat(result.at("/data/setup/track").asString()).isEqualTo("WIND");
		assertThat(json.readTree(send("GET", url + "BREATHING", cookie, null).body())
				.at("/data/setup/place").asString()).isEqualTo("PLUM");
	}

	@Test
	void 탈퇴_요청은_진행_중_수련을_정산한_뒤_로그인_세션을_종료한다() throws Exception {
		var admission = enter(130);
		String url = "/api/users/me";
		var response = send("DELETE", url, admission.cookie(), null);
		assertThat(response.statusCode()).isEqualTo(204);
		assertThat(jdbc.queryForObject("SELECT status FROM focus_sessions WHERE id = ?", String.class,
				admission.id().toString())).isEqualTo("ENDED");
		assertRewardStorage(admission.id(), 2);
		assertThat(send("GET", "/api/sessions/active?clientDeviceId=" + admission.device(),
				admission.cookie(), null).statusCode()).isEqualTo(401);
	}

	private UUID insertPlan(Admission admission, int startsAt, int endsAt) {
		UUID id = UUID.randomUUID();
		jdbc.update("""
				INSERT INTO plans (id, user_id, title, color_key, starts_at, ends_at, target_minutes)
				SELECT ?, user_id, '계획 검증', 'BLUE', TIMESTAMPADD(SECOND, ?, started_at),
				TIMESTAMPADD(SECOND, ?, started_at), 1 FROM focus_sessions WHERE id = ?
				""", id.toString(), startsAt, endsAt, admission.id().toString());
		return id;
	}

	private HttpResponse<String> send(String method, String path, String cookie, Object body) throws Exception {
		var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
				.header("Content-Type", "application/json")
				.header("Cookie", cookie)
				.method(method, body == null ? HttpRequest.BodyPublishers.noBody()
						: HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body))).build();
		return http.send(request, HttpResponse.BodyHandlers.ofString());
	}

	private Map<String, String> endBody(String device, Instant endedAt) {
		return Map.of("clientDeviceId", device, "endedAt", endedAt.toString());
	}

	private String endPath(Admission admission) {
		return "/api/sessions/" + admission.id() + "/end";
	}

	private Admission enter() throws Exception {
		return enter(75);
	}

	private Admission enter(int secondsAgo) throws Exception {
		String cookie = createLogin();
		String device = UUID.randomUUID().toString();
		Instant startedAt = Instant.now().minusSeconds(secondsAgo).truncatedTo(ChronoUnit.MICROS);
		var response = startSession(cookie, device, startedAt);
		assertThat(response.statusCode()).isEqualTo(201);
		var id = UUID.fromString(json.readTree(response.body()).path("data").path("id").asString());
		return new Admission(cookie, device, id, startedAt);
	}

	private HttpResponse<String> startSession(String cookie, String device, Instant start) throws Exception {
		return post("/api/sessions", cookie, Map.of(
				"clientKey", UUID.randomUUID().toString(), "clientDeviceId", device, "kind", "BREATHING",
				"title", "이벤트 검증", "placeCode", "PLUM", "startedAt", start.toString()));
	}

	private String createLogin() throws Exception {
		String nickname = "이벤트" + UUID.randomUUID().toString().substring(0, 8);
		User user = User.signUp(nickname, User.Sect.HWASAN, Instant.now());
		userDao.insert(user);
		users.add(user);
		var response = post("/api/dev/login", null, Map.of("nickname", nickname));
		assertThat(response.statusCode()).isEqualTo(200);
		return response.headers().firstValue("Set-Cookie").orElseThrow().split(";", 2)[0];
	}

	private Map<String, Object> event(String type, String source, String reason, Instant at) {
		var event = new LinkedHashMap<String, Object>();
		event.put("eventId", UUID.randomUUID().toString());
		event.put("type", type);
		event.put("source", source);
		event.put("reason", reason);
		event.put("occurredAt", at.toString());
		return event;
	}

	private Map<String, Object> batch(String device, Object... events) {
		return Map.of("clientDeviceId", device, "events", List.of(events));
	}

	private HttpResponse<String> post(String path, String cookie, Object body) throws Exception {
		var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
				.header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)));
		if (cookie != null) {
			request.header("Cookie", cookie);
		}
		return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
	}

	private void assertError(HttpResponse<String> response, int status, String code) {
		assertThat(response.statusCode()).isEqualTo(status);
		assertThat(json.readTree(response.body()).path("error").path("code").asString()).isEqualTo(code);
	}
}
