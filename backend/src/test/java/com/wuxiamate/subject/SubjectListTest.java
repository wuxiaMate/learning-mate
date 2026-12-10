package com.wuxiamate.subject;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.jdbc.core.JdbcTemplate;

import com.wuxiamate.user.dto.User;
import com.wuxiamate.user.dao.UserDao;

/**
 * 과목 조회, 선택, 수정 및 삭제 API 검증
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles({"local", "test"})
class SubjectListTest {

	@LocalServerPort
	private int port;

	@Autowired
	private UserDao userDao;

	@Autowired
	private JdbcTemplate jdbc;

	private final HttpClient http = HttpClient.newHttpClient();
	private final List<UUID> userIds = new ArrayList<>();

	/**
	 * 테스트용 과목과 세션, 사용자 정리
	 * 1. 등록한 사용자의 과목과 세션 삭제
	 * 2. 테스트 사용자 삭제
	 */
	@AfterEach
	void cleanUp() {
		for (UUID userId : userIds) {
			jdbc.update("DELETE FROM session_rewards WHERE user_id = ?", userId.toString());
			jdbc.update("DELETE FROM focus_sessions WHERE user_id = ?", userId.toString());
			jdbc.update("DELETE FROM exams WHERE user_id = ?", userId.toString());
			jdbc.update("DELETE FROM subjects WHERE user_id = ?", userId.toString());
			jdbc.update("DELETE FROM SPRING_SESSION WHERE principal_name = ?", userId.toString());
			userDao.deleteById(userId);
		}
	}

	/**
	 * 과목 목록의 사용자 범위와 순서 검증
	 * 1. 미로그인 요청과 과목이 없는 로그인 사용자 조회
	 * 2. 서로 다른 사용자의 과목을 저장 순서와 다르게 생성
	 * 3. 내 과목만 정렬 순서대로 색상과 함께 반환되는지 확인
	 */
	@Test
	void 과목이_없으면_빈_목록을_반환하고_내_과목만_순서와_색상대로_조회한다() throws Exception {
		assertThat(send("GET", "/api/subjects", null, null).statusCode()).isEqualTo(401);
		User owner = createUser();
		String cookie = login(owner);
		HttpResponse<String> empty = send("GET", "/api/subjects", cookie, null);
		assertThat(empty.statusCode()).isEqualTo(200);
		assertThat(empty.body()).contains("\"data\":[]");

		User other = createUser();
		jdbc.update("""
				INSERT INTO subjects (id, user_id, name, color_key, sort_order) VALUES
				    (?, ?, '자료구조', 'SAND', 5), (?, ?, '운영체제', 'INK', 2), (?, ?, '다른 사용자 과목', 'PINE', 0)
				""", UUID.randomUUID().toString(), owner.getId().toString(),
				UUID.randomUUID().toString(), owner.getId().toString(), UUID.randomUUID().toString(), other.getId().toString());

		HttpResponse<String> list = send("GET", "/api/subjects", cookie, null);
		assertThat(list.statusCode()).isEqualTo(200);
		assertThat(list.body()).containsSubsequence(
				"\"name\":\"운영체제\"", "\"colorKey\":\"INK\"", "\"sortOrder\":2",
				"\"name\":\"자료구조\"", "\"colorKey\":\"SAND\"", "\"sortOrder\":5");
		assertThat(list.body()).doesNotContain("다른 사용자 과목");
	}

	/** 1. 내 과목의 이름에서 대소문자와 기호를 구분해 검색하고 목록 순서 유지 */
	@Test
	void 내_과목만_이름_일부로_검색한다() throws Exception {
		String cookie = login(createUser());
		String other = login(createUser());
		for (String name : List.of("기초 자료구조", "고급 자료구조", "운영체제", "SQL_기초", "sqlX기초")) {
			assertThat(send("POST", "/api/subjects", cookie,
					"{\"name\":\"" + name + "\",\"colorKey\":\"PINE\"}").statusCode()).isEqualTo(201);
		}
		assertThat(send("POST", "/api/subjects", other,
				"{\"name\":\"다른 사용자 자료구조\",\"colorKey\":\"PINE\"}").statusCode()).isEqualTo(201);

		String query = URLEncoder.encode(" 자료구조 ", StandardCharsets.UTF_8);
		var result = send("GET", "/api/subjects?q=" + query, cookie, null);
		assertThat(result.statusCode()).isEqualTo(200);
		assertThat(result.body()).containsSubsequence("기초 자료구조", "고급 자료구조")
				.doesNotContain("운영체제", "다른 사용자 자료구조");
		assertThat(send("GET", "/api/subjects?q=_", cookie, null).body())
				.contains("SQL_기초").doesNotContain("sqlX기초");
		assertThat(send("GET", "/api/subjects?q=sql", cookie, null).body())
				.contains("sqlX기초").doesNotContain("SQL_기초");
		assertThat(send("GET", "/api/subjects?q=missing", cookie, null).body()).contains("\"data\":[]");
		assertThat(send("GET", "/api/subjects?q=" + "A".repeat(41), cookie, null).statusCode()).isEqualTo(400);
		assertThat(send("GET", "/api/subjects?q=SQL", null, null).statusCode()).isEqualTo(401);
	}

	/**
	 * 고유 무호를 가진 테스트 사용자 생성
	 * 1. 사용자 저장 후 정리 목록에 ID 추가
	 */
	private User createUser() {
		String nickname = "과목" + UUID.randomUUID().toString().substring(0, 8);
		User user = User.signUp(nickname, User.Sect.HWASAN, Instant.now());
		userDao.insert(user);
		userIds.add(user.getId());
		return user;
	}

	/**
	 * 로컬 테스트 로그인
	 * 1. 사용자 무호로 로그인
	 * 2. 응답에서 세션 쿠키 추출
	 */
	private String login(User user) throws Exception {
		HttpResponse<String> response = send("POST", "/api/dev/login", null,
				"{\"nickname\":\"" + user.getNickname() + "\"}");
		assertThat(response.statusCode()).isEqualTo(200);
		return response.headers().firstValue("Set-Cookie").orElseThrow().split(";", 2)[0];
	}

	/**
	 * 과목 선택과 즉석 추가 검증
	 * 1. 앞뒤 공백을 제거한 같은 이름의 요청을 두 번 보내고 행 수 확인
	 * 2. 대소문자가 다른 이름이 별도 행으로 만들어지는지 확인
	 */
	@Test
	void 즉석_추가를_반복하면_같은_과목을_돌려준다() throws Exception {
		User user = createUser();
		String cookie = login(user);
		HttpResponse<String> old = send("POST", "/api/subjects/resolve", cookie, "{\"name\":\" DB \"}");
		assertThat(old.statusCode()).isEqualTo(200);
		assertThat(old.body()).contains("\"name\":\"DB\"", "\"colorKey\":\"PINE\"");
		assertThat(send("POST", "/api/subjects/resolve", cookie, "{\"name\":\"DB\"}").body())
				.isEqualTo(old.body());
		assertThat(send("POST", "/api/subjects/resolve", cookie, "{\"name\":\"db\"}").statusCode())
				.isEqualTo(200);
		assertThat(jdbc.queryForList("SELECT name FROM subjects WHERE user_id = ? ORDER BY sort_order",
				String.class, user.getId().toString())).containsExactly("DB", "db");
	}

	/**
	 * 과목 이름 길이와 등록 한도 검증
	 * 1. 1,000개째로 이모지 40자의 이름을 등록
	 * 2. 41자와 자유 수련 이름은 400으로 거절
	 * 3. 한도에 도달해도 기존 과목은 선택 가능하고 신규 등록만 422 반환
	 */
	@Test
	void 한도에_도달해도_기존_이름을_선택할_수_있다() throws Exception {
		User user = createUser();
		String cookie = login(user);
		jdbc.batchUpdate("INSERT INTO subjects (id, user_id, name, color_key, sort_order) VALUES (?, ?, ?, 'PINE', ?)",
				IntStream.rangeClosed(1, 999)
						.mapToObj(index -> new Object[] {UUID.randomUUID().toString(), user.getId().toString(), "과목 " + index, index})
						.toList());
		String path = "/api/subjects/resolve";
		String longestName = "📚".repeat(40);
		assertThat(send("POST", path, cookie, "{\"name\":\"" + longestName + "📚\"}").statusCode()).isEqualTo(400);
		assertThat(send("POST", path, cookie, "{\"name\":\"자유 수련\"}").statusCode()).isEqualTo(400);
		assertThat(send("POST", path, cookie, "{\"name\":\"" + longestName + "\"}").statusCode()).isEqualTo(200);
		assertThat(send("POST", path, cookie, "{\"name\":\"과목 1\"}").statusCode()).isEqualTo(200);
		HttpResponse<String> overLimit = send("POST", path, cookie, "{\"name\":\"새 과목\"}");
		assertThat(overLimit.statusCode()).isEqualTo(422);
		assertThat(overLimit.body()).contains("SUBJECT_LIMIT", "과목이 너무 많아요");
	}

	/**
	 * 과목 수정·정렬과 완전 삭제 검증
	 * 1. 과목과 시험 연결을 만든 후 과목 이름·색상·순서 갱신
	 * 2. 중복 이름과 다른 사용자의 삭제 요청 거절 확인
	 * 3. 과목 삭제 후 시험 연결과 수련 과목 참조만 제거. 순공과 보상 및 재등록 시 신규 ID 확인
	 */
	@Test
	void 과목을_옮기고_삭제하면_시험_연결도_사라진다() throws Exception {
		User user = createUser();
		String cookie = login(user);
		assertThat(send("POST", "/api/subjects", cookie, "{\"name\":\"물리\",\"colorKey\":\"SAND\"}").statusCode())
				.isEqualTo(201);
		assertThat(send("POST", "/api/subjects", cookie, "{\"name\":\"영어\",\"colorKey\":\"INK\"}").statusCode())
				.isEqualTo(201);
		String userId = user.getId().toString();
		String subjectId = jdbc.queryForObject("SELECT id FROM subjects WHERE user_id = ? AND name = '영어'",
				String.class, userId);
		String examId = UUID.randomUUID().toString();
		jdbc.update("INSERT INTO exams (id, user_id, name, exam_date) VALUES (?, ?, '시험', CURRENT_DATE)", examId, userId);
		jdbc.update("INSERT INTO exam_subjects (exam_id, subject_id) VALUES (?, ?)", examId, subjectId);
		String sessionId = UUID.randomUUID().toString();
		jdbc.update("""
				INSERT INTO focus_sessions (id, user_id, round_no, client_key, kind, title, subject_id, place_code,
				    current_state, state_changed_at, status, end_reason, client_device_id, started_at, ended_at,
				    last_seen_at, focus_seconds, calc_version)
				VALUES (?, ?, 1, ?, 'BREATHING', '영어 수련', ?, 'PLUM', 'FOCUS', CURRENT_TIMESTAMP(6),
				    'ENDED', 'USER', 'test', TIMESTAMPADD(MINUTE, -10, CURRENT_TIMESTAMP(6)), CURRENT_TIMESTAMP(6),
				    CURRENT_TIMESTAMP(6), 600, 1)
				""", sessionId, userId, UUID.randomUUID().toString(), subjectId);
		jdbc.update("""
				INSERT INTO session_rewards (id, session_id, user_id, status, amount, base_minutes, multiplier,
				    rule_version, calc_input)
				VALUES (?, ?, ?, 'GRANTED', 10, 10, 1, 'test', JSON_OBJECT())
				""", UUID.randomUUID().toString(), sessionId, userId);
		String path = "/api/subjects/" + subjectId;
		assertThat(send("PUT", path, cookie, "{\"name\":\"물리\",\"colorKey\":\"INK\",\"position\":1}").statusCode())
				.isEqualTo(409);
		assertThat(send("PUT", path, cookie, "{\"name\":\"영문법\",\"colorKey\":\"CRIMSON\",\"position\":1}").statusCode())
				.isEqualTo(200);
		assertThat(send("GET", "/api/subjects", cookie, null).body())
				.containsSubsequence("\"name\":\"영문법\"", "\"colorKey\":\"CRIMSON\"", "\"name\":\"물리\"");
		assertThat(send("DELETE", path, login(createUser()), null).statusCode()).isEqualTo(404);
		assertThat(send("DELETE", path, cookie, null).statusCode()).isEqualTo(204);
		assertThat(jdbc.queryForObject("SELECT count(*) FROM exam_subjects WHERE exam_id = ?", Integer.class, examId))
				.isZero();
		assertThat(jdbc.queryForMap("SELECT subject_id, focus_seconds FROM focus_sessions WHERE id = ?", sessionId))
				.containsEntry("subject_id", null).containsEntry("focus_seconds", 600);
		assertThat(jdbc.queryForObject("SELECT amount FROM session_rewards WHERE session_id = ?", Integer.class, sessionId))
				.isEqualTo(10);
		assertThat(send("POST", "/api/subjects/resolve", cookie, "{\"name\":\"영문법\"}").body())
				.doesNotContain(subjectId)
				.contains("\"name\":\"영문법\"");
	}

	/**
	 * HTTP 요청 전송
	 * 1. 전달받은 본문과 세션 쿠키를 요청에 추가
	 * 2. 상태와 응답 본문 반환
	 */
	private HttpResponse<String> send(String method, String path, String cookie, String body) throws Exception {
		HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
		if (cookie != null) {
			request.header("Cookie", cookie);
		}
		if (body == null) {
			request.method(method, HttpRequest.BodyPublishers.noBody());
		} else {
			request.header("Content-Type", "application/json")
					.method(method, HttpRequest.BodyPublishers.ofString(body));
		}
		return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
	}
}
