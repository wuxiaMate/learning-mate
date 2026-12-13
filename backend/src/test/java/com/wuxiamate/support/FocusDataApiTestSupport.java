package com.wuxiamate.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import com.wuxiamate.user.dao.UserDao;
import com.wuxiamate.user.dto.User;
import com.wuxiamate.user.service.AccountPurgeService;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 순공·랭킹 통합 테스트용 로그인, 수련 데이터와 고정 시계 지원 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
		properties = "app.ranking.scheduling-enabled=false")
@ActiveProfiles({"local", "test"})
@Import(FocusDataApiTestSupport.TestTime.class)
public abstract class FocusDataApiTestSupport {
	@Autowired
	protected JdbcTemplate jdbcTemplate;
	@Autowired
	protected TestClock testClock;
	@Autowired
	protected AccountPurgeService accountPurgeService;
	@Autowired
	private UserDao userDao;
	@LocalServerPort
	private int port;

	private final HttpClient httpClient = HttpClient.newHttpClient();
	private final JsonMapper jsonMapper = JsonMapper.builder().build();
	private final List<User> users = new ArrayList<>();

	// ------------------------------------------------------------
	// 1. 테스트 계정 관리 및 인증 요청
	// ------------------------------------------------------------

	/** 1. 생성한 계정의 로그인 세션을 삭제하고 계정과 하위 데이터 정리 */
	@AfterEach
	void deleteFixtures() {
		for (User user : users) {
			jdbcTemplate.update("DELETE FROM SPRING_SESSION WHERE principal_name = ?", user.getId().toString());
			accountPurgeService.purge(user.getId());
		}
	}

	/** 1. 임의의 무호로 화산파 계정을 생성하고 검증 종료 시 정리할 목록에 등록 */
	protected User user() {
		User user = User.signUp("검증" + UUID.randomUUID().toString().substring(0, 8),
				User.Sect.HWASAN, testClock.instant());
		userDao.insert(user);
		users.add(user);
		return user;
	}

	/**
	 * 1. 개발용 로그인 경로로 테스트 계정의 로그인 요청
	 * 2. 성공 상태 확인 후 응답 쿠키에서 다음 요청에 쓸 쿠키 쌍 반환
	 */
	protected String cookie(User user) throws Exception {
		var request = HttpRequest.newBuilder(uri("/api/dev/login"))
				.header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString("{\"nickname\":\"" + user.getNickname() + "\"}"));
		var response = httpClient.send(request.build(), HttpResponse.BodyHandlers.ofString());
		assertThat(response.statusCode()).isEqualTo(200);
		return response.headers().firstValue("Set-Cookie").orElseThrow().split(";", 2)[0];
	}

	/**
	 * 1. 쿠키가 지정된 경우에만 인증 헤더를 첨부해 GET 요청
	 * 2. 예상 HTTP 상태를 검증하고 JSON 응답 반환
	 */
	protected JsonNode get(String path, String cookie, int expectedStatus) throws Exception {
		var request = HttpRequest.newBuilder(uri(path));
		if (cookie != null) {
			request.header("Cookie", cookie);
		}
		var response = httpClient.send(request.GET().build(), HttpResponse.BodyHandlers.ofString());
		assertThat(response.statusCode()).as(response.body()).isEqualTo(expectedStatus);
		return jsonMapper.readTree(response.body());
	}

	// ------------------------------------------------------------
	// 2. 수련 데이터 저장과 요청 주소 구성
	// ------------------------------------------------------------

	/**
	 * 1. 수련 상태와 시작 시각을 지정해 운기 조식 테스트 세션 저장
	 * 2. 종료 시각이 있으면 결과값도 입력하고 생성한 세션 식별자 반환
	 */
	protected UUID session(User user, int round, String status, Instant start, Instant end) {
		UUID id = UUID.randomUUID();
		jdbcTemplate.update("""
				INSERT INTO focus_sessions
				(id, user_id, round_no, client_key, kind, title, place_code, current_state, state_changed_at,
				 status, client_device_id, started_at, ended_at, last_seen_at, focus_seconds,
				 away_seconds, unknown_seconds, calc_version, end_reason)
				VALUES (?, ?, ?, ?, 'BREATHING', '검증', 'YARD', 'FOCUS', ?, ?, ?, ?, ?, ?, ?, 0, 0, ?, ?)
				""", id.toString(), user.getId().toString(), round, UUID.randomUUID().toString(), utc(start),
				status, UUID.randomUUID().toString(), utc(start), end == null ? null : utc(end), utc(start),
				end == null ? null : end.getEpochSecond() - start.getEpochSecond(), end == null ? null : 1,
				end == null ? null : "USER");
		return id;
	}

	/** 1. 지정한 상태·순번과 시작·종료 시각의 차이를 수련 구간으로 저장 */
	protected void segment(UUID session, int seq, String state, Instant start, Instant end) {
		jdbcTemplate.update("""
				INSERT INTO focus_segments (id, session_id, seq, state, started_at, ended_at, seconds)
				VALUES (?, ?, ?, ?, ?, ?, ?)
				""", UUID.randomUUID().toString(), session.toString(), seq, state, utc(start), utc(end),
				end.getEpochSecond() - start.getEpochSecond());
	}

	/** 1. 데이터베이스 DATETIME에 넣을 UTC 기준 날짜·시각 반환 */
	protected LocalDateTime utc(Instant instant) {
		return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
	}

	/** 1. 테스트 서버의 실제 할당 포트에 요청 경로를 붙여 주소 구성 */
	protected URI uri(String path) {
		return URI.create("http://localhost:" + port + path);
	}

	/** 테스트 중 교체할 수 있는 시계를 우선 빈으로 등록 */
	@TestConfiguration
	static class TestTime {
		/** 1. 통합 테스트 전용 시계 생성 */
		@Bean
		@Primary
		TestClock testClock() {
			return new TestClock();
		}
	}

	/** 서비스 시각을 고정하거나 이동할 수 있는 UTC 테스트 시계 */
	protected static class TestClock extends Clock {
		private volatile Instant now = Instant.now();

		/** 1. 이후 조회가 사용할 테스트 기준 시각 교체 */
		public void set(Instant instant) {
			now = instant;
		}

		/** 1. 테스트 시계의 기본 시간대인 UTC 반환 */
		@Override
		public ZoneId getZone() {
			return ZoneOffset.UTC;
		}

		/** 1. 현재 테스트 시각과 지정한 시간대를 사용하는 고정 시계 반환 */
		@Override
		public Clock withZone(ZoneId zone) {
			return Clock.fixed(now, zone);
		}

		/** 1. 현재 설정된 테스트 기준 시각 반환 */
		@Override
		public Instant instant() {
			return now;
		}
	}
}
