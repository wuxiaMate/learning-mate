package com.wuxiamate.plan;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import com.wuxiamate.user.dao.UserDao;
import com.wuxiamate.user.dto.User;
import com.wuxiamate.user.service.AccountPurgeService;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 실제 MySQL과 HTTP를 사용하는 계획 편집 API 검증 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles({"local", "test"})
class PlanApiTest {

	private static final Instant NOW = Instant.parse("2026-12-09T03:00:00Z");
	private static final String PLANS = "/api/plans";
	private static final String SERIES = PLANS + "/series";
	private final HttpClient http = HttpClient.newHttpClient();
	private final JsonMapper json = JsonMapper.builder().build();
	private final List<UUID> users = new ArrayList<>();

	@LocalServerPort
	private int port;
	@Autowired
	private UserDao userDao;
	@Autowired
	private JdbcTemplate jdbc;
	@Autowired
	private AccountPurgeService purgeService;

	/** 1. 반복 편집의 한국 날짜 기준 고정 */
	@TestConfiguration
	static class FixedTime {
		@Bean
		@Primary
		Clock planClock() {
			return Clock.fixed(NOW, ZoneOffset.UTC);
		}
	}

	/** 1. 테스트 계정과 연결된 수련, 계획, 반복 규칙 및 세션 정리 */
	@AfterEach
	void cleanUp() {
		for (UUID userId : users) {
			String id = userId.toString();
			jdbc.update("UPDATE plans SET pushed_by_session_id = NULL WHERE user_id = ?", id);
			jdbc.update("DELETE FROM focus_sessions WHERE user_id = ?", id);
			jdbc.update("DELETE FROM plans WHERE user_id = ?", id);
			jdbc.update("DELETE FROM plan_series WHERE user_id = ?", id);
			jdbc.update("DELETE FROM exams WHERE user_id = ?", id);
			jdbc.update("DELETE FROM subjects WHERE user_id = ?", id);
			jdbc.update("DELETE FROM SPRING_SESSION WHERE principal_name = ?", id);
			userDao.deleteById(userId);
		}
	}

	/** 1. 본인 계획만 입관에 연결하고 일정에서 수련 중으로 집계 */
	@Test
	void 입관에서_본인_계획만_연결하고_일정에_표시한다() throws Exception {
		String owner = login(createUser());
		String other = login(createUser());
		JsonNode saved = data(send("POST", PLANS, owner,
				plan("계획 수련", "2026-12-09", "12:00", "13:00", 30, null)));
		String planId = saved.path("id").asString();
		String request = """
				{"clientKey":"%s","clientDeviceId":"%s","kind":"SECLUSION",
				"title":"계획 수련","targetSeconds":1800,"placeCode":"CAVE","startedAt":"%s","planId":"%s"}
				""".formatted(UUID.randomUUID(), UUID.randomUUID(), NOW, planId);

		assertThat(send("POST", "/api/sessions", other, request).statusCode()).isEqualTo(404);
		var started = send("POST", "/api/sessions", owner, request);
		assertThat(started.statusCode()).isEqualTo(201);
		assertThat(data(started).path("planId").asString()).isEqualTo(planId);
		assertThat(data(send("POST", "/api/sessions", owner, request)).path("planId").asString())
				.isEqualTo(planId);

		var schedule = send("GET", PLANS + "/schedule?from=2026-12-09&to=2026-12-09", owner, null);
		assertThat(data(schedule).path("plans").get(0).path("active").asBoolean()).isTrue();
	}

	/** 1. 자정 넘김의 양쪽 조회, 겹침 응답, 인접 시간 허용 검증 */
	@Test
	void 자정을_넘는_계획을_양쪽_날짜에서_조회하고_겹침을_막는다() throws Exception {
		User owner = createUser();
		String cookie = login(owner);
		String draft = plan("자료구조", "2026-12-09", "23:00", "01:50", 100, null);
		assertThat(send("POST", PLANS, null, draft).statusCode()).isEqualTo(401);
		var created = send("POST", PLANS, cookie, draft);
		assertThat(created.statusCode()).isEqualTo(201);
		JsonNode saved = data(created);
		assertThat(saved.path("startsAt").asString()).isEqualTo("2026-12-09T14:00:00Z");
		assertThat(saved.path("endsAt").asString()).isEqualTo("2026-12-09T16:50:00Z");
		for (String date : List.of("2026-12-09", "2026-12-10")) {
			assertThat(data(send("GET", PLANS + "?from=" + date + "&to=" + date, cookie, null)).size()).isEqualTo(1);
		}
		String conflictBody = plan("충돌", "2026-12-10", "01:40", "02:00", 10, null)
				.replace("\"title\":\"충돌\"", "\"title\":\"충돌\",\"subjectName\":\"새 과목\"");
		var conflict = send("POST", PLANS, cookie, conflictBody);
		assertThat(conflict.statusCode()).isEqualTo(409);
		assertThat(conflict.body()).contains("PLAN_OVERLAP", "자료구조", "2026-12-09T16:50:00Z");
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM subjects WHERE user_id = ?", Integer.class,
				owner.getId().toString())).isZero();
		assertThat(send("POST", PLANS, cookie, plan("인접", "2026-12-10", "01:50", "02:00", 10, null))
				.statusCode()).isEqualTo(201);
		assertThat(send("POST", PLANS, cookie, plan("목표 초과", "2026-12-10", "08:00", "08:10", 11, null))
				.statusCode()).isEqualTo(400);
	}

	/** 1. 종료 시각 00:00을 다음 날 자정으로 계산 */
	@Test
	void 자정부터_다음_날_자정까지_24시간_계획을_저장할_수_있다() throws Exception {
		String cookie = login(createUser());
		var response = send("POST", PLANS, cookie, plan("하루 계획", "2026-12-20", "00:00", "00:00", 1440, null));
		assertThat(response.statusCode()).isEqualTo(201);
		assertThat(data(response).path("startsAt").asString()).isEqualTo("2026-12-19T15:00:00Z");
		assertThat(data(response).path("endsAt").asString()).isEqualTo("2026-12-20T15:00:00Z");
		assertThat(data(send("GET", PLANS + "?from=2026-12-21&to=2026-12-21", cookie, null)).size()).isZero();
	}

	/** 1. 소유권, 시험 선택 제한, 기존 연결 이름, 버전 충돌 검증 */
	@Test
	void 이전_시험_이름을_유지하고_다른_사용자나_오래된_버전의_수정을_차단한다() throws Exception {
		User owner = createUser();
		User other = createUser();
		String cookie = login(owner);
		String otherCookie = login(other);
		String examId = UUID.randomUUID().toString();
		jdbc.update("INSERT INTO exams (id, user_id, name, exam_date) VALUES (?, ?, '연결 시험', '2026-12-09')",
				examId, owner.getId().toString());
		String draft = withExam(plan("계획", "2026-12-01", "12:00", "13:00", 20, null), examId);
		assertThat(send("POST", PLANS, otherCookie, draft).statusCode()).isEqualTo(404);
		var created = send("POST", PLANS, cookie, draft);
		assertThat(created.statusCode()).isEqualTo(201);
		String path = PLANS + "/" + data(created).path("id").asString();
		assertThat(send("GET", path, otherCookie, null).statusCode()).isEqualTo(404);
		assertThat(send("GET", PLANS + "/1-1-1-1-1", cookie, null).statusCode()).isEqualTo(400);
		jdbc.update("UPDATE exams SET deleted_at = CURRENT_TIMESTAMP(6) WHERE id = ?", examId);
		assertThat(send("POST", PLANS, cookie, draft).statusCode()).isEqualTo(404);
		String update = withExam(plan("수정 계획", "2026-12-01", "12:00", "13:00", 20, 0), examId);
		var changed = send("PUT", path, cookie, update);
		assertThat(changed.statusCode()).isEqualTo(200);
		assertThat(data(changed).path("examName").asString()).isEqualTo("연결 시험");
		assertThat(data(changed).path("version").asInt()).isEqualTo(1);
		assertThat(send("PUT", path, cookie, update).body()).contains("CONCURRENT_MODIFICATION");
		assertThat(send("DELETE", path + "?version=0", cookie, null).statusCode()).isEqualTo(409);
	}

	/** 1. 반복 충돌 건너뜀과 재생성 시 오늘·분리·삭제·수련 행 보존 검증 */
	@Test
	void 반복을_바꿔도_오늘과_분리하거나_지우거나_수련한_날은_유지한다() throws Exception {
		User owner = createUser();
		String cookie = login(owner);
		assertThat(send("POST", PLANS, cookie, plan("기존 일정", "2026-12-14", "08:15", "08:45", 20, null))
				.statusCode()).isEqualTo(201);
		var created = send("POST", SERIES, cookie, series("2026-12-09", "2026-12-14", "DAILY", "[]", "08:00", null));
		assertThat(created.statusCode()).isEqualTo(201);
		JsonNode createdData = data(created);
		assertThat(createdData.path("skippedDates").toString()).isEqualTo("[\"2026-12-14\"]");
		String seriesPath = SERIES + "/" + createdData.path("series").path("id").asString();
		String today = planPath(cookie, "2026-12-09");
		String detached = planPath(cookie, "2026-12-10");
		String hidden = planPath(cookie, "2026-12-11");
		String trained = planPath(cookie, "2026-12-12");
		String regenerated = planPath(cookie, "2026-12-13");
		assertThat(send("PUT", detached, cookie, plan("하루만 변경", "2026-12-10", "10:00", "11:00", 25, 0))
				.body()).contains("\"detached\":true");
		assertThat(send("DELETE", hidden + "?version=0", cookie, null).statusCode()).isEqualTo(204);
		addEndedSession(owner, trained.substring(PLANS.length() + 1));
		assertThat(send("DELETE", trained + "?version=0", cookie, null).body()).contains("PLAN_OCCURRENCE_PROTECTED");

		assertThat(send("PUT", seriesPath, cookie, series(null, "2026-12-12", "DAILY", "[]", "09:00", 0))
				.statusCode()).isEqualTo(200);
		assertThat(send("GET", regenerated, cookie, null).statusCode()).isEqualTo(404);
		assertThat(send("PUT", seriesPath, cookie, series(null, "2026-12-14", "DAILY", "[]", "09:00", 1))
				.statusCode()).isEqualTo(200);
		assertThat(send("GET", hidden, cookie, null).statusCode()).isEqualTo(404);
		assertThat(data(send("GET", today, cookie, null)).path("startsAt").asString()).isEqualTo("2026-12-08T23:00:00Z");
		assertThat(data(send("GET", detached, cookie, null)).path("title").asString()).isEqualTo("하루만 변경");
		assertThat(data(send("GET", trained, cookie, null)).path("startsAt").asString()).isEqualTo("2026-12-11T23:00:00Z");
		assertThat(data(send("GET", regenerated, cookie, null)).path("startsAt").asString()).isEqualTo("2026-12-13T00:00:00Z");
		assertThat(data(send("GET", seriesPath, cookie, null)).path("version").asInt()).isEqualTo(2);
	}

	/** 1. 지정 요일, 종료일 필수, 최대 범위, 지난 반복 계획 삭제 차단 검증 */
	@Test
	void 반복_규칙은_요일과_기간을_검사하고_지난_반복_계획을_보존한다() throws Exception {
		String cookie = login(createUser());
		assertThat(send("POST", SERIES, cookie, series("2026-12-07", "2027-12-09", "WEEKLY", "[1]", "08:00", null))
				.statusCode()).isEqualTo(400);
		assertThat(send("POST", SERIES, cookie, series("2026-12-07", null, "WEEKLY", "[1]", "08:00", null))
				.statusCode()).isEqualTo(400);
		assertThat(send("POST", SERIES, cookie, series("2026-12-07", "2026-12-14", "WEEKLY", "[]", "08:00", null))
				.statusCode()).isEqualTo(400);
		var created = send("POST", SERIES, cookie, series("2026-12-07", "2026-12-14", "WEEKLY", "[1,4]", "08:00", null));
		assertThat(created.statusCode()).isEqualTo(201);
		assertThat(data(created).path("series").path("weekdays").toString()).isEqualTo("[1,4]");
		assertThat(data(send("GET", PLANS + "?from=2026-12-07&to=2026-12-14", cookie, null)).size()).isEqualTo(3);
		String past = planPath(cookie, "2026-12-07");
		assertThat(send("DELETE", past + "?version=0", cookie, null).statusCode()).isEqualTo(409);
		assertThat(send("PUT", past, cookie, plan("날짜 변경", "2026-12-15", "09:00", "10:00", 25, 0))
				.statusCode()).isEqualTo(200);
		assertThat(send("DELETE", past + "?version=1", cookie, null).body()).contains("PLAN_OCCURRENCE_PROTECTED");
	}

	/** 1. 선택한 회차까지 유지하고 그 뒤의 보호 대상이 아닌 회차만 삭제 */
	@Test
	void 반복_삭제는_선택한_회차_뒤의_보호되지_않은_회차만_숨긴다() throws Exception {
		User owner = createUser();
		String cookie = login(owner);
		String other = login(createUser());
		var created = send("POST", SERIES, cookie, series("2026-12-08", "2026-12-16", "DAILY", "[]", "08:00", null));
		assertThat(created.statusCode()).isEqualTo(201);
		String seriesPath = SERIES + "/" + data(created).path("series").path("id").asString();
		String past = planPath(cookie, "2026-12-08");
		String today = planPath(cookie, "2026-12-09");
		String preceding = planPath(cookie, "2026-12-10");
		String anchor = planPath(cookie, "2026-12-11");
		String detached = planPath(cookie, "2026-12-12");
		String trained = planPath(cookie, "2026-12-13");
		String removed = planPath(cookie, "2026-12-14");
		String alreadyHidden = planPath(cookie, "2026-12-15");
		String last = planPath(cookie, "2026-12-16");
		String deletePath = seriesPath + "/after/" + anchor.substring(PLANS.length() + 1);
		assertThat(send("PUT", detached, cookie, plan("하루만 변경", "2026-12-12", "10:00", "11:00", 25, 0))
				.statusCode()).isEqualTo(200);
		addEndedSession(owner, trained.substring(PLANS.length() + 1));
		assertThat(send("DELETE", alreadyHidden + "?version=0", cookie, null).statusCode()).isEqualTo(204);

		assertThat(send("DELETE", deletePath + "?version=0", other, null).statusCode()).isEqualTo(404);
		assertThat(send("DELETE", deletePath + "?version=1", cookie, null).statusCode()).isEqualTo(409);
		var unrelated = send("POST", PLANS, cookie, plan("별도 일정", "2026-12-16", "12:00", "13:00", 25, null));
		assertThat(unrelated.statusCode()).isEqualTo(201);
		String otherPlanId = data(unrelated).path("id").asString();
		assertThat(send("DELETE", seriesPath + "/after/" + otherPlanId + "?version=0", cookie, null)
				.statusCode()).isEqualTo(404);
		assertThat(send("GET", removed, cookie, null).statusCode()).isEqualTo(200);
		var deleted = send("DELETE", deletePath + "?version=0", cookie, null);
		assertThat(deleted.statusCode()).isEqualTo(200);
		assertThat(data(deleted).path("deletedPlanIds").toString()).contains(
				removed.substring(PLANS.length() + 1), last.substring(PLANS.length() + 1));
		assertThat(data(deleted).path("deletedPlanIds").size()).isEqualTo(2);
		for (String path : List.of(past, today, preceding, anchor, detached, trained)) {
			var retained = send("GET", path, cookie, null);
			assertThat(retained.statusCode()).isEqualTo(200);
			assertThat(data(retained).path("seriesStopped").asBoolean()).isTrue();
		}
		for (String path : List.of(removed, alreadyHidden, last)) {
			assertThat(send("GET", path, cookie, null).statusCode()).isEqualTo(404);
		}
		assertThat(send("PUT", seriesPath, cookie, series(null, "2026-12-16", "DAILY", "[]", "09:00", 1))
				.statusCode()).isEqualTo(404);
		assertThat(data(send("GET", PLANS + "/schedule?from=2026-12-08&to=2026-12-16", cookie, null))
				.path("plans").size()).isEqualTo(7);
	}

	/** 1. 같은 사용자·시간에 동시에 등록하면 한 요청만 성공하는지 확인 */
	@Test
	void 동시에_겹치는_계획을_등록할_수_없다() throws Exception {
		String cookie = login(createUser());
		String body = plan("동시 요청", "2026-12-09", "10:00", "11:00", 30, null);
		try (var executor = Executors.newFixedThreadPool(2)) {
			var first = executor.submit(() -> send("POST", PLANS, cookie, body).statusCode());
			var second = executor.submit(() -> send("POST", PLANS, cookie, body).statusCode());
			assertThat(List.of(first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS)))
					.containsExactlyInAnyOrder(201, 409);
		}
	}

	/** 1. 주간 계획의 확정 순공, 진행 중 상태와 계획 없는 종료 수련 조회 확인 */
	@Test
	void 주간_일정은_연결_순공과_수련_상태를_집계하고_숨긴_계획의_수련도_표시한다() throws Exception {
		User owner = createUser();
		String cookie = login(owner);
		String otherCookie = login(createUser());
		var response = send("POST", PLANS, cookie, plan("연결 계획", "2026-12-09", "10:00", "11:00", 30, null));
		assertThat(response.statusCode()).isEqualTo(201);
		String id = data(response).path("id").asString();
		String sessionId = addEndedSession(owner, id);
		jdbc.update("""
				INSERT INTO focus_sessions (id, user_id, round_no, client_key, kind, title, plan_id, place_code,
				    current_state, state_changed_at, status, client_device_id, started_at, last_seen_at)
				VALUES (?, ?, 2, ?, 'BREATHING', '진행 수련', ?, 'PLUM', 'FOCUS',
				    '2026-12-09 02:00:00', 'ACTIVE', 'test', '2026-12-09 02:00:00', '2026-12-09 02:00:00')
				""", UUID.randomUUID().toString(), owner.getId().toString(), UUID.randomUUID().toString(), id);
		String path = PLANS + "/schedule?from=2026-12-07&to=2026-12-13";
		var schedule = send("GET", path, cookie, null);
		assertThat(schedule.statusCode()).isEqualTo(200);
		JsonNode entry = data(schedule).path("plans").get(0);
		assertThat(entry.path("plan").path("id").asString()).isEqualTo(id);
		assertThat(entry.path("actualFocusSeconds").asLong()).isEqualTo(1800);
		assertThat(entry.path("active").asBoolean()).isTrue();
		assertThat(data(schedule).path("unplannedSessions").size()).isZero();
		assertThat(data(send("GET", path, otherCookie, null)).path("plans").size()).isZero();

		assertThat(send("DELETE", PLANS + "/" + id + "?version=0", cookie, null).statusCode()).isEqualTo(204);
		JsonNode after = data(send("GET", path, cookie, null));
		assertThat(after.path("plans").size()).isZero();
		assertThat(after.path("unplannedSessions").size()).isEqualTo(1);
		assertThat(after.path("unplannedSessions").get(0).path("id").asString()).isEqualTo(sessionId);
		assertThat(after.path("unplannedSessions").get(0).path("deletedPlanTitle").asString()).isEqualTo("연결 계획");
		assertThat(data(send("GET", path, otherCookie, null)).path("unplannedSessions").size()).isZero();
	}

	/** 1. 일반 계획 숨김 시 수련 참조 유지, 계정 영구 삭제 시 양방향 참조 정리 확인 */
	@Test
	void 계획_숨김은_수련을_남기고_계정_삭제는_계획도_정리한다() throws Exception {
		User owner = createUser();
		String cookie = login(owner);
		var created = send("POST", PLANS, cookie, plan("수련 연결", "2026-12-09", "10:00", "11:00", 30, null));
		assertThat(created.statusCode()).isEqualTo(201);
		String id = data(created).path("id").asString();
		String ended = addEndedSession(owner, id);
		jdbc.update("UPDATE plans SET pushed_by_session_id = ? WHERE id = ?", ended, id);
		assertThat(send("DELETE", PLANS + "/" + id + "?version=0", cookie, null).statusCode()).isEqualTo(204);
		assertThat(send("GET", PLANS + "/" + id, cookie, null).statusCode()).isEqualTo(404);
		assertThat(jdbc.queryForObject("SELECT plan_id FROM focus_sessions WHERE id = ?", String.class, ended))
				.isEqualTo(id);
		purgeService.purge(owner.getId());
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM plans WHERE id = ?", Integer.class, id)).isZero();
	}

	/** 1. 고유 무호로 테스트 사용자 생성 */
	private User createUser() {
		User user = User.signUp("계획" + UUID.randomUUID().toString().substring(0, 8), User.Sect.HWASAN, NOW);
		userDao.insert(user);
		users.add(user.getId());
		return user;
	}

	/** 1. 개발 로그인으로 세션 쿠키 발급 */
	private String login(User user) throws Exception {
		var response = send("POST", "/api/dev/login", null, "{\"nickname\":\"" + user.getNickname() + "\"}");
		assertThat(response.statusCode()).isEqualTo(200);
		return response.headers().firstValue("Set-Cookie").orElseThrow().split(";", 2)[0];
	}

	/** 1. 날짜로 조회한 첫 계획의 상세 경로 반환 */
	private String planPath(String cookie, String date) throws Exception {
		var response = send("GET", PLANS + "?from=" + date + "&to=" + date, cookie, null);
		assertThat(response.statusCode()).isEqualTo(200);
		return PLANS + "/" + data(response).get(0).path("id").asString();
	}

	/** 1. 계획을 참조하는 종료 세션 추가 */
	private String addEndedSession(User user, String planId) {
		String id = UUID.randomUUID().toString();
		jdbc.update("""
				INSERT INTO focus_sessions (id, user_id, round_no, client_key, kind, title, plan_id, place_code,
				    current_state, state_changed_at, status, end_reason, client_device_id, started_at, ended_at,
				    last_seen_at, focus_seconds, calc_version)
				VALUES (?, ?, 1, ?, 'BREATHING', '계획 수련', ?, 'PLUM', 'FOCUS', '2026-12-09 02:00:00',
				    'ENDED', 'USER', 'test', '2026-12-09 01:30:00', '2026-12-09 02:00:00',
				    '2026-12-09 02:00:00', 1800, 1)
				""", id, user.getId().toString(), UUID.randomUUID().toString(), planId);
		return id;
	}

	/** 1. 일반 계획 JSON 본문 생성 */
	private String plan(String title, String date, String start, String end, int target, Integer version) {
		return """
				{"date":"%s","version":%s,"details":{"title":"%s","startTime":"%s","endTime":"%s",
				"targetMinutes":%d,"colorKey":"BLUE"}}
				""".formatted(date, version, title, start, end, target);
	}

	/** 1. 요청 본문에 선택한 시험 ID 삽입 */
	private String withExam(String body, String examId) {
		return body.replace("\"details\":{", "\"details\":{\"examId\":\"" + examId + "\",");
	}

	/** 1. 반복 규칙 JSON 본문 생성 */
	private String series(String from, String to, String type, String weekdays, String start, Integer version) {
		return """
				{"startsOn":%s,"endsOn":%s,"repeatType":"%s","weekdays":%s,"version":%s,
				"details":{"title":"반복 일정","startTime":"%s","endTime":"%s","targetMinutes":30,"colorKey":"GREEN"}}
				""".formatted(json.writeValueAsString(from), json.writeValueAsString(to), type, weekdays, version, start,
						start.startsWith("08") ? "09:00" : "10:00");
	}

	/** 1. 공통 API 응답에서 데이터 읽기 */
	private JsonNode data(HttpResponse<String> response) {
		return json.readTree(response.body()).path("data");
	}

	/** 1. 세션 쿠키와 본문을 실어 HTTP 요청 전송 */
	private HttpResponse<String> send(String method, String path, String cookie, String body) throws Exception {
		var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
		if (cookie != null) request.header("Cookie", cookie);
		if (body != null) request.header("Content-Type", "application/json");
		request.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
		return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
	}
}
