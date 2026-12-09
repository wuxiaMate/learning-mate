package com.wuxiamate.exam;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import com.wuxiamate.user.dao.UserDao;
import com.wuxiamate.user.dto.User;
import com.wuxiamate.user.service.AccountPurgeService;

import tools.jackson.databind.json.JsonMapper;

/** 시험 관리 HTTP API와 MySQL 영속성 검증 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles({"local", "test"})
class ExamApiTest {

	private static final String EXAMS = "/api/exams";
	private final HttpClient http = HttpClient.newHttpClient();
	private final JsonMapper json = JsonMapper.builder().build();
	private final List<User> users = new ArrayList<>();

	@LocalServerPort
	private int port;
	@Autowired
	private UserDao userDao;
	@Autowired
	private JdbcTemplate jdbc;
	@Autowired
	private AccountPurgeService purgeService;

	/** 1. 테스트 사용자의 계획 참조와 계정 정리 */
	@AfterEach
	void cleanUp() {
		for (User user : users) {
			String id = user.getId().toString();
			jdbc.update("DELETE FROM plans WHERE user_id = ?", id);
			jdbc.update("DELETE FROM focus_sessions WHERE user_id = ?", id);
			jdbc.update("DELETE FROM exams WHERE user_id = ?", id);
			jdbc.update("DELETE FROM subjects WHERE user_id = ?", id);
			jdbc.update("DELETE FROM SPRING_SESSION WHERE principal_name = ?", id);
			userDao.deleteById(user.getId());
		}
	}

	/** 1. 등록·조회·지난 시험 수정과 과목 연결 교체 확인 */
	@Test
	void 등록하고_과목을_여러_개_연결하며_지난_시험도_수정한다() throws Exception {
		assertThat(send("GET", EXAMS, null, null).statusCode()).isEqualTo(401);
		User owner = createUser();
		String cookie = login(owner);
		String math = addSubject(owner);
		String english = addSubject(owner);
		assertThat(send("GET", EXAMS, cookie, null).body()).contains("\"data\":[]");

		var created = send("POST", EXAMS, cookie, draft("  정보처리기사  ", "2026-12-03", math, english, math));
		assertThat(created.statusCode()).isEqualTo(201);
		var id = json.readTree(created.body()).path("data").path("id").asString();
		assertThat(created.body()).contains("\"name\":\"정보처리기사\"", math, english);
		assertThat(countLinks(id)).isEqualTo(2);

		assertThat(send("POST", EXAMS, cookie, draft("지난 시험", "2026-11-30")).statusCode()).isEqualTo(201);
		assertThat(send("GET", EXAMS, cookie, null).body())
				.containsSubsequence("지난 시험", "정보처리기사").contains(math, english);
		assertThat(send("PUT", EXAMS + "/" + id, cookie, draft("시험 이름 변경", "2026-11-29")).statusCode())
				.isEqualTo(200);
		assertThat(countLinks(id)).isZero();
		assertThat(send("GET", EXAMS, cookie, null).body())
				.containsSubsequence("시험 이름 변경", "지난 시험").contains("\"subjectIds\":[]");
	}

	/** 1. 잘못된 입력은 400, 접근할 수 없는 시험·과목은 404 반환 확인 */
	@Test
	void 남의_시험과_과목을_사용할_수_없고_잘못된_값은_저장하지_않는다() throws Exception {
		User owner = createUser();
		User other = createUser();
		String cookie = login(owner);
		String otherCookie = login(other);
		String subjectId = addSubject(owner);
		String otherSubject = addSubject(other);
		var created = send("POST", EXAMS, cookie, draft("내 시험", "2026-12-09", subjectId));
		assertThat(created.statusCode()).isEqualTo(201);
		String id = json.readTree(created.body()).path("data").path("id").asString();
		String path = EXAMS + "/" + id;

		assertThat(send("GET", EXAMS, otherCookie, null).body()).doesNotContain(id);
		assertThat(send("PUT", path, otherCookie, draft("다른 사용자", "2026-12-09")).body())
				.contains("EXAM_NOT_FOUND");
		assertThat(send("DELETE", path, otherCookie, null).statusCode()).isEqualTo(404);
		assertThat(send("DELETE", EXAMS + "/bad-id", cookie, null).statusCode()).isEqualTo(400);
		assertThat(send("POST", EXAMS, cookie, draft("가".repeat(41), "2026-12-09")).statusCode()).isEqualTo(400);
		assertThat(send("POST", EXAMS, cookie, draft("시험", "2026-02-30")).statusCode()).isEqualTo(400);
		assertThat(send("PUT", path, cookie, draft("실패한 변경", "2026-12-09", otherSubject)).body())
				.contains("SUBJECT_NOT_FOUND");
		assertThat(send("GET", EXAMS, cookie, null).body()).contains("내 시험", subjectId)
				.doesNotContain("실패한 변경", otherSubject);
	}

	/** 1. 숨김 삭제 이후에도 계획과 수련 기록이 시험 이름을 조회할 수 있는지 확인 */
	@Test
	void 시험을_숨겨도_계획과_수련_기록의_참조를_유지한다() throws Exception {
		User owner = createUser();
		String cookie = login(owner);
		var created = send("POST", EXAMS, cookie, draft("DB 시험", "2026-12-09", addSubject(owner)));
		assertThat(created.statusCode()).isEqualTo(201);
		String id = json.readTree(created.body()).path("data").path("id").asString();
		String userId = owner.getId().toString();
		jdbc.update("""
				INSERT INTO plans (id, user_id, exam_id, title, color_key, starts_at, ends_at, target_minutes)
				VALUES (?, ?, ?, 'DB 공부', 'BLUE', '2026-12-07 01:00:00', '2026-12-07 02:00:00', 30)
				""", UUID.randomUUID().toString(), userId, id);
		jdbc.update("""
				INSERT INTO focus_sessions (id, user_id, round_no, client_key, kind, title, exam_id, place_code,
				    current_state, state_changed_at, status, end_reason, client_device_id, started_at, ended_at,
				    last_seen_at, focus_seconds, calc_version)
				VALUES (?, ?, 1, ?, 'BREATHING', 'DB 수련', ?, 'PLUM', 'FOCUS', CURRENT_TIMESTAMP(6),
				    'ENDED', 'USER', 'test', TIMESTAMPADD(MINUTE, -10, CURRENT_TIMESTAMP(6)), CURRENT_TIMESTAMP(6),
				    CURRENT_TIMESTAMP(6), 600, 1)
				""", UUID.randomUUID().toString(), userId, UUID.randomUUID().toString(), id);

		assertThat(send("DELETE", EXAMS + "/" + id, cookie, null).statusCode()).isEqualTo(204);
		assertThat(send("GET", EXAMS, cookie, null).body()).contains("\"data\":[]");
		assertThat(send("DELETE", EXAMS + "/" + id, cookie, null).statusCode()).isEqualTo(404);
		assertThat(jdbc.queryForObject("SELECT deleted_at IS NOT NULL FROM exams WHERE id = ?", Boolean.class, id)).isTrue();
		assertThat(jdbc.queryForObject("""
				SELECT e.name FROM exams e JOIN plans p ON p.exam_id = e.id
				JOIN focus_sessions f ON f.exam_id = e.id WHERE e.id = ?
				""", String.class, id)).isEqualTo("DB 시험");
	}

	/** 1. 계정 영구 삭제가 숨긴 시험과 연결 행도 제거하는지 확인 */
	@Test
	void 계정_영구_삭제에_시험과_과목_연결도_포함된다() throws Exception {
		User owner = createUser();
		String cookie = login(owner);
		var created = send("POST", EXAMS, cookie, draft("DB 시험", "2026-12-09", addSubject(owner)));
		assertThat(created.statusCode()).isEqualTo(201);
		String id = json.readTree(created.body()).path("data").path("id").asString();
		assertThat(send("DELETE", EXAMS + "/" + id, cookie, null).statusCode()).isEqualTo(204);
		purgeService.purge(owner.getId());
		assertThat(countLinks(id)).isZero();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM exams WHERE id = ?", Integer.class, id)).isZero();
	}

	/** 1. 고유 테스트 사용자 저장 및 정리 목록 등록 */
	private User createUser() {
		User user = User.signUp("시험" + UUID.randomUUID().toString().substring(0, 8), User.Sect.HWASAN, Instant.now());
		userDao.insert(user);
		users.add(user);
		return user;
	}

	/** 1. 개발 로그인 후 브라우저 세션 쿠키 반환 */
	private String login(User user) throws Exception {
		var response = send("POST", "/api/dev/login", null, "{\"nickname\":\"" + user.getNickname() + "\"}");
		assertThat(response.statusCode()).isEqualTo(200);
		return response.headers().firstValue("Set-Cookie").orElseThrow().split(";", 2)[0];
	}

	/** 1. 지정한 사용자의 테스트 과목 저장 */
	private String addSubject(User user) {
		String id = UUID.randomUUID().toString();
		jdbc.update("INSERT INTO subjects (id, user_id, name, color_key, sort_order) VALUES (?, ?, ?, 'PINE', 0)",
				id, user.getId().toString(), id);
		return id;
	}

	/** 1. 시험에 연결된 과목 행 수 조회 */
	private int countLinks(String id) {
		return jdbc.queryForObject("SELECT COUNT(*) FROM exam_subjects WHERE exam_id = ?", Integer.class, id);
	}

	/** 1. 시험 등록·수정 본문 구성 */
	private String draft(String name, String date, String... subjectIds) {
		return """
				{"name":"%s","examDate":"%s","subjectIds":%s}
				""".formatted(name, date, json.writeValueAsString(subjectIds));
	}

	/** 1. 본문과 세션 쿠키를 포함해 HTTP 요청 전송 */
	private HttpResponse<String> send(String method, String path, String cookie, String body) throws Exception {
		var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
		if (cookie != null) request.header("Cookie", cookie);
		if (body != null) request.header("Content-Type", "application/json");
		request.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
		return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
	}
}
