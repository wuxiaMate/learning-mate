package com.wuxiamate.focus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import com.wuxiamate.focus.dto.request.StartFocusSessionRequest;
import com.wuxiamate.focus.enums.SessionKind;
import com.wuxiamate.focus.enums.SessionPlace;
import com.wuxiamate.focus.service.FocusSessionService;
import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.user.dao.UserDao;
import com.wuxiamate.user.dto.User;
import com.wuxiamate.user.service.AccountPurgeService;

@SpringBootTest
@ActiveProfiles({"local", "test"})
class FocusSessionStartTest {

	@Autowired
	private FocusSessionService focusSessionService;

	@Autowired
	private UserDao userDao;

	@Autowired
	private AccountPurgeService accountPurgeService;

	@Autowired
	private JdbcTemplate jdbc;

	private UUID userId;

	@BeforeEach
	void createUser() {
		String nickname = "입관" + UUID.randomUUID().toString().substring(0, 8);
		User user = User.signUp(nickname, User.Sect.HWASAN, Instant.now());
		userDao.insert(user);
		userId = user.getId();
	}

	@AfterEach
	void removeUser() {
		if (userId != null) {
			accountPurgeService.purge(userId);
		}
	}

	@Test
	void 입관한_과목과_시험을_서버_기록에_저장한다() {
		UUID subject = UUID.randomUUID();
		UUID exam = UUID.randomUUID();
		jdbc.update("INSERT INTO subjects (id, user_id, name) VALUES (?, ?, '과목')",
				subject.toString(), userId.toString());
		jdbc.update("INSERT INTO exams (id, user_id, name, exam_date) VALUES (?, ?, '시험', '2099-01-01')",
				exam.toString(), userId.toString());
		var request = new StartFocusSessionRequest(UUID.randomUUID(), UUID.randomUUID(), SessionKind.SECLUSION,
				"시험 준비", 120, SessionPlace.CAVE, OffsetDateTime.now(), "PC_WEB", "test-build", null, subject, exam);
		var result = focusSessionService.start(userId, request).session();
		var active = focusSessionService.active(userId, request.clientDeviceId()).orElseThrow().session();
		assertThat(active.getId()).isEqualTo(result.getId());
		assertThat(active.getSubjectId()).isEqualTo(subject);
		assertThat(active.getExamId()).isEqualTo(exam);
	}

	@Test
	void 요청을_재시도하면_같은_세션과_시작_시각을_돌려준다() {
		var request = request(UUID.randomUUID(), UUID.randomUUID());
		var created = focusSessionService.start(userId, request);
		var replayed = focusSessionService.start(userId, request);

		assertThat(created.created()).isTrue();
		assertThat(replayed.created()).isFalse();
		assertThat(replayed.session().getId()).isEqualTo(created.session().getId());
		assertThat(replayed.session().getStartedAt()).isEqualTo(created.session().getStartedAt());
		assertThat(replayed.session().getRoundNo()).isEqualTo(1);
		assertThat(replayed.session().getClientPlatform()).isEqualTo("PC_WEB");
		assertThat(replayed.session().getClientAppVersion()).isEqualTo("test-build");
		assertThat(jdbc.queryForMap("SELECT client_platform, client_app_version FROM focus_sessions WHERE id = ?",
				created.session().getId().toString()))
				.containsEntry("client_platform", "PC_WEB")
				.containsEntry("client_app_version", "test-build");
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM session_events WHERE session_id = ? AND type = 'START'",
				Integer.class, created.session().getId().toString())).isEqualTo(1);
		assertThatThrownBy(() -> focusSessionService.start(userId, request(request.clientKey(), UUID.randomUUID())))
				.isInstanceOfSatisfying(BusinessException.class,
						error -> assertThat(error.code()).isEqualTo(ErrorCode.SESSION_ALREADY_ACTIVE));
	}

	@Test
	void 같은_사용자의_동시_입관은_진행_중인_세션_한_개만_만든다() throws Exception {
		try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
			var startTogether = new CountDownLatch(1);
			var first = executor.submit(() -> startAfter(startTogether));
			var second = executor.submit(() -> startAfter(startTogether));
			startTogether.countDown();

			assertThat(new String[] {first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS)})
					.containsExactlyInAnyOrder("CREATED", ErrorCode.SESSION_ALREADY_ACTIVE.name());
		}
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM focus_sessions WHERE user_id = ? AND status = 'ACTIVE'",
				Integer.class, userId.toString())).isEqualTo(1);
	}

	@Test
	void 계정_파기는_입관_기록과_이벤트를_함께_지운다() {
		var result = focusSessionService.start(userId, request(UUID.randomUUID(), UUID.randomUUID()));
		String sessionId = result.session().getId().toString();
		String ownerId = userId.toString();

		accountPurgeService.purge(userId);
		userId = null;

		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE id = ?", Integer.class, ownerId)).isZero();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM focus_sessions WHERE id = ?", Integer.class, sessionId)).isZero();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM session_events WHERE session_id = ?",
				Integer.class, sessionId)).isZero();
	}

	@Test
	void 활성_수련은_내_계정과_시작한_기기에서만_조회한다() {
		UUID deviceId = UUID.randomUUID();
		assertThat(focusSessionService.active(userId, deviceId)).isEmpty();
		var started = focusSessionService.start(userId, request(UUID.randomUUID(), deviceId)).session();

		assertThat(focusSessionService.active(userId, deviceId))
				.map(result -> result.session().getId()).contains(started.getId());
		assertThat(focusSessionService.active(UUID.randomUUID(), deviceId)).isEmpty();
		assertThatThrownBy(() -> focusSessionService.active(userId, UUID.randomUUID()))
				.isInstanceOfSatisfying(BusinessException.class,
						error -> assertThat(error.code()).isEqualTo(ErrorCode.SESSION_ON_OTHER_DEVICE));
	}

	@Test
	void 자동_종료된_결과는_수련_소유자에게만_반환한다() {
		UUID deviceId = UUID.randomUUID();
		var started = focusSessionService.start(userId, request(UUID.randomUUID(), deviceId)).session();
		assertThatThrownBy(() -> focusSessionService.autoEnded(userId, started.getId()))
				.isInstanceOfSatisfying(BusinessException.class,
						error -> assertThat(error.code()).isEqualTo(ErrorCode.SESSION_NOT_FOUND));

		jdbc.update("""
				UPDATE focus_sessions
				SET status = 'ENDED', ended_at = started_at, end_reason = 'CONNECTION_LOST',
					focus_seconds = 0, calc_version = 1
				WHERE id = ?
				""", started.getId().toString());

		assertThat(focusSessionService.active(userId, deviceId)).isEmpty();
		var ended = focusSessionService.autoEnded(userId, started.getId());
		assertThat(ended.getEndedAt()).isEqualTo(started.getStartedAt());
		assertThat(ended.getFocusSeconds()).isZero();
		assertThat(ended.getEndReason()).isEqualTo("CONNECTION_LOST");
		assertThatThrownBy(() -> focusSessionService.autoEnded(UUID.randomUUID(), started.getId()))
				.isInstanceOfSatisfying(BusinessException.class,
						error -> assertThat(error.code()).isEqualTo(ErrorCode.SESSION_NOT_FOUND));
	}

	private String startAfter(CountDownLatch startTogether) throws InterruptedException {
		startTogether.await();
		try {
			focusSessionService.start(userId, request(UUID.randomUUID(), UUID.randomUUID()));
			return "CREATED";
		} catch (BusinessException error) {
			return error.code().name();
		}
	}

	private StartFocusSessionRequest request(UUID clientKey, UUID deviceId) {
		var startedAt = OffsetDateTime.ofInstant(Instant.now().minusSeconds(10), ZoneOffset.ofHours(9))
				.withNano(123_456_789);
		return new StartFocusSessionRequest(clientKey, deviceId, SessionKind.SECLUSION,
				"집중 수련", 120, SessionPlace.CAVE, startedAt, "PC_WEB", "test-build", null, null, null);
	}
}
