package com.wuxiamate.room;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.net.http.WebSocketHandshakeException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;

import com.wuxiamate.room.scheduler.RoomActivityCleanupJob;
import com.wuxiamate.room.scheduler.RoomInactiveHostJob;
import com.wuxiamate.room.websocket.RoomSignalHandler;
import com.wuxiamate.support.FocusDataApiTestSupport;
import com.wuxiamate.user.service.AccountPurgeService;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 실제 로그인과 소켓을 포함한 방 운영 통합 검증 */
class RoomApiTest extends FocusDataApiTestSupport {
	@LocalServerPort
	private int port;
	@Autowired
	private RoomSignalHandler roomSignals;
	@Autowired
	private RoomActivityCleanupJob roomActivityCleanup;
	@Autowired
	private RoomInactiveHostJob roomInactiveHostJob;
	@Autowired
	private AccountPurgeService accountPurgeService;

	// ------------------------------------------------------------
	// 1. 초대와 공지
	// ------------------------------------------------------------

	/** 1. 초대 만료와 코드 검색 후에도 입장 조건 유지 검증 */
	@Test
	void invitationIsTemporaryAndSearchPreservesEntryChecks() throws Exception {
		String host = cookie(user());
		String guest = cookie(user());
		String name = "Study" + UUID.randomUUID().toString().substring(0, 8);
		String id = postRoom(host, """
				{"requestKey":"%s","name":"%s","category":"CODING","goalMinutes":60,
				 "password":"0042","description":"100%% done"}
				""".formatted(UUID.randomUUID(), name), 201).path("data").path("id").asText();
		String path = "/api/rooms/" + id;
		String issue = path + "/invite";
		String resolve = "/api/rooms/invite?code=";
		Instant original = testClock.instant();
		try {
			assertThat(get("/api/rooms?category=CODING&q=" + name.toLowerCase(), guest, 200)
					.path("data").path("totalCount").asInt()).isOne();
			assertThat(get("/api/rooms?category=LANGUAGE&q=" + name, guest, 200)
					.path("data").path("totalCount").asInt()).isZero();
			get(issue, guest, 404);
			post(guest, issue, "{}", 403);
			String code = post(host, issue, "{}", 200).path("data").path("code").asText();
			assertThat(code).hasSize(12);
			assertThat(get(resolve + code.toLowerCase(), guest, 200).path("data").path("id").asText()).isEqualTo(id);
			post(guest, path + "/participations", "{\"password\":\"1111\"}", 403);
			String next = post(host, issue, "{}", 200).path("data").path("code").asText();
			get(resolve + code, guest, 404);
			get(resolve + next, guest, 200);
			testClock.set(original.plus(1, ChronoUnit.DAYS));
			get(resolve + next, guest, 404);
		} finally {
			testClock.set(original);
			jdbcTemplate.update("DELETE FROM room_activity_logs WHERE room_id = ?", id);
			jdbcTemplate.update("DELETE FROM room_members WHERE room_id = ?", id);
			jdbcTemplate.update("DELETE FROM study_rooms WHERE id = ?", id);
		}
	}

	/** 1. 첫 공지 고정 후 같은 생성 요청을 재전송해 중복 생성 방지 확인 */
	@Test
	void createsRoomWithPinnedNoticeAndSafelyRetries() throws Exception {
		var host = user();
		String cookie = cookie(host);
		String requestKey = UUID.randomUUID().toString();
		String body = """
				{"requestKey":"%s","name":"아침 방","category":"LANGUAGE","goalMinutes":180,
				 "password":"0042","description":"매일 아침","firstNotice":"안녕하세요","nicknameRule":"닉네임 뒤에 과목"}
				""".formatted(requestKey);
		String roomId = null;
		try {
			var created = postRoom(cookie, body, 201).path("data");
			roomId = created.path("id").asText();
			assertThat(created.path("capacity").asInt()).isEqualTo(12);
			assertThat(created.path("memberCount").asInt()).isEqualTo(1);
			assertThat(created.path("passwordProtected").asBoolean()).isTrue();
			assertThat(created.has("password")).isFalse();
			assertThat(postRoom(cookie, body, 201).path("data").path("id").asText()).isEqualTo(roomId);
			assertThat(jdbcTemplate.queryForObject("""
					SELECT COUNT(*) FROM room_notices WHERE room_id = ? AND pinned = TRUE AND body = '안녕하세요'
					""", Integer.class, roomId)).isEqualTo(1);
			assertThat(jdbcTemplate.queryForObject("""
					SELECT COUNT(*) FROM room_activity_logs WHERE room_id = ? AND type = 'NOTICE_POSTED'
					""", Integer.class, roomId)).isEqualTo(1);
			assertThat(jdbcTemplate.queryForObject("""
					SELECT password_hash FROM study_rooms WHERE id = ?
					""", String.class, roomId)).startsWith("$2").isNotEqualTo("0042");
			postRoom(cookie, body.replace("0042", "4"), 400);
		} finally {
			if (roomId != null) {
				jdbcTemplate.update("DELETE FROM room_activity_logs WHERE room_id = ?", roomId);
				jdbcTemplate.update("DELETE FROM room_notices WHERE room_id = ?", roomId);
				jdbcTemplate.update("DELETE FROM room_members WHERE room_id = ?", roomId);
				jdbcTemplate.update("DELETE FROM study_rooms WHERE id = ?", roomId);
			}
		}
	}

	/** 1. 멤버 전용 방 정보와 공개 공지 조회 확인 */
	@Test
	void noticeBoardReturnsRoomDetailsAndVisibleNoticesToMembers() throws Exception {
		String host = cookie(user());
		String guest = cookie(user());
		String id = postRoom(host, """
				{"requestKey":"%s","name":"공지 수련방","category":"CODING","goalMinutes":120,
				 "description":"함께 공부","nicknameRule":"과목 붙이기","firstNotice":"고정 공지"}
				""".formatted(UUID.randomUUID()), 201).path("data").path("id").asText();
		String room = "/api/rooms/" + id;
		try {
			var board = get(room + "/notices", host, 200).path("data");
			assertThat(board.path("room").path("description").asText()).isEqualTo("함께 공부");
			assertThat(board.path("nicknameRule").asText()).isEqualTo("과목 붙이기");
			assertThat(board.path("hostNickname").asText()).isNotBlank();
			assertThat(board.path("owned").asBoolean()).isTrue();
			var pinned = board.path("notices").get(0);
			assertThat(pinned.path("pinned").asBoolean()).isTrue();
			assertThat(pinned.path("text").asText()).isEqualTo("고정 공지");
			get(room + "/notices", guest, 404);
			post(guest, room + "/participations", "{\"nickname\":\"새멤버\"}", 200);

			String member = board.path("myMemberId").asText();
			String notice = pinned.path("id").asText();
			jdbcTemplate.update("""
					INSERT INTO room_notices
					    (id, room_id, author_member_id, body, created_at, updated_at, deleted_at)
					VALUES (UUID(), ?, ?, '일반 공지', NOW(6) + INTERVAL 1 DAY, NOW(6), NULL),
					       (UUID(), ?, ?, '숨김 공지', NOW(6), NOW(6), NOW(6))
					""", id, member, id, member);
			jdbcTemplate.update("""
					INSERT INTO room_notice_replies (id, notice_id, author_member_id, body, created_at, deleted_at)
					VALUES (UUID(), ?, ?, '둘째', NOW(6), NULL),
					       (UUID(), ?, ?, '첫째', NOW(6) - INTERVAL 1 MINUTE, NULL),
					       (UUID(), ?, ?, '숨김 답변', NOW(6), NOW(6))
					""", notice, member, notice, member, notice, member);
			var memberBoard = get(room + "/notices", guest, 200).path("data");
			assertThat(memberBoard.path("owned").asBoolean()).isFalse();
			var notices = memberBoard.path("notices");
			assertThat(notices).extracting(item -> item.path("text").asText())
					.containsExactly("고정 공지", "일반 공지");
			assertThat(notices.get(0).path("replies")).extracting(item -> item.path("text").asText())
					.containsExactly("첫째", "둘째");
		} finally {
			jdbcTemplate.update("DELETE FROM room_participations WHERE room_id = ?", id);
			jdbcTemplate.update("DELETE FROM room_activity_logs WHERE room_id = ?", id);
			jdbcTemplate.update("DELETE FROM room_notices WHERE room_id = ?", id);
			jdbcTemplate.update("DELETE FROM room_members WHERE room_id = ?", id);
			jdbcTemplate.update("DELETE FROM study_rooms WHERE id = ?", id);
		}
	}

	/** 1. 방장의 공지 등록·변경·삭제와 활동 이력 검증 */
	@Test
	void hostManagesNoticesAndRecordsPosts() throws Exception {
		String host = cookie(user());
		String guest = cookie(user());
		String id = postRoom(host, """
				{"requestKey":"%s","name":"공지 관리","category":"CODING","goalMinutes":120}
				""".formatted(UUID.randomUUID()), 201).path("data").path("id").asText();
		String room = "/api/rooms/" + id;
		String notices = room + "/notices";
		try {
			String body = "{\"text\":\"  모의고사 일정  \"}";
			post(guest, notices, body, 404);
			post(guest, room + "/participations", "{\"nickname\":\"새멤버\"}", 200);
			post(guest, notices, body, 403);
			post(host, notices, "{\"text\":\"  \"}", 400);
			post(host, notices, "{\"text\":\"" + "가".repeat(301) + "\"}", 400);
			var created = post(host, notices, body, 201).path("data").path("notices").get(0);
			assertThat(created.path("text").asText()).isEqualTo("모의고사 일정");
			assertThat(created.path("pinned").asBoolean()).isFalse();
			String notice = notices + "/" + created.path("id").asText();
			String pin = "{\"pinned\":true,\"version\":0}";
			write("PATCH", guest, notice, pin, 403);
			assertThat(write("PATCH", host, notice, pin, 200).path("data")
					.path("notices").get(0).path("pinned").asBoolean()).isTrue();
			assertThat(get(room + "/activities", guest, 200).path("data").path("items"))
					.anySatisfy(item -> assertThat(item.path("type").asText()).isEqualTo("NOTICE_POSTED"));
			write("PATCH", host, notice, pin, 409);
			assertThat(write("PATCH", host, notice, "{\"pinned\":false,\"version\":1}", 200)
					.path("data").path("notices").get(0).path("pinned").asBoolean()).isFalse();
			assertThat(write("DELETE", host, notice + "?version=2", "", 200).path("data").path("notices"))
					.isEmpty();
			assertThat(jdbcTemplate.queryForObject("""
					SELECT COUNT(*) FROM room_notices WHERE room_id = ? AND deleted_at IS NOT NULL
					""", Integer.class, id)).isEqualTo(1);
		} finally {
			jdbcTemplate.update("DELETE FROM room_participations WHERE room_id = ?", id);
			jdbcTemplate.update("DELETE FROM room_activity_logs WHERE room_id = ?", id);
			jdbcTemplate.update("DELETE FROM room_notices WHERE room_id = ?", id);
			jdbcTemplate.update("DELETE FROM room_members WHERE room_id = ?", id);
			jdbcTemplate.update("DELETE FROM study_rooms WHERE id = ?", id);
		}
	}

	/** 1. 멤버 답글 작성 후 작성자와 방장만 삭제 가능함을 확인 */
	@Test
	void membersReplyAndOnlyAuthorOrHostCanHideReplies() throws Exception {
		String host = cookie(user());
		String author = cookie(user());
		String other = cookie(user());
		String outsider = cookie(user());
		String id = postRoom(host, """
				{"requestKey":"%s","name":"공지 답변 방","category":"CODING","goalMinutes":120,"firstNotice":"공지"}
				""".formatted(UUID.randomUUID()), 201).path("data").path("id").asText();
		String room = "/api/rooms/" + id;
		try {
			post(author, room + "/participations", "{\"nickname\":\"답변멤버\"}", 200);
			post(other, room + "/participations", "{\"nickname\":\"다른멤버\"}", 200);
			String noticeId = get(room + "/notices", host, 200).path("data").path("notices")
					.get(0).path("id").asText();
			String replies = room + "/notices/" + noticeId + "/replies";
			post(outsider, replies, "{\"text\":\"외부 접근\"}", 404);
			post(author, replies, "{\"text\":\"   \"}", 400);
			post(author, replies, "{\"text\":\"" + "가".repeat(201) + "\"}", 400);
			var first = post(author, replies, "{\"text\":\"  확인했어요  \"}", 201)
					.path("data").path("notices").get(0).path("replies").get(0);
			assertThat(first.path("author").asText()).isEqualTo("답변멤버");
			assertThat(first.path("text").asText()).isEqualTo("확인했어요");
			assertThat(first.path("mine").asBoolean()).isTrue();
			String replyId = first.path("id").asText();
			write("DELETE", other, replies + "/" + replyId, "", 403);
			write("DELETE", host, room + "/notices/" + UUID.randomUUID() + "/replies/" + replyId, "", 404);
			assertThat(send("DELETE", author, room + "/members/me", "").statusCode()).isEqualTo(204);
			post(author, room + "/participations", "{\"nickname\":\"돌아온멤버\"}", 200);
			assertThat(get(room + "/notices", author, 200).path("data").path("notices").get(0)
					.path("replies").get(0).path("mine").asBoolean()).isTrue();
			assertThat(write("DELETE", author, replies + "/" + replyId, "", 200)
					.path("data").path("notices").get(0).path("replies")).isEmpty();
			var second = post(other, replies, "{\"text\":\"다른 멤버의 답변\"}", 201)
					.path("data").path("notices").get(0).path("replies").get(0);
			assertThat(write("DELETE", host, replies + "/" + second.path("id").asText(), "", 200)
					.path("data").path("notices").get(0).path("replies")).isEmpty();
			assertThat(jdbcTemplate.queryForObject("""
					SELECT COUNT(*) FROM room_notice_replies WHERE notice_id = ? AND deleted_at IS NOT NULL
					""", Integer.class, noticeId)).isEqualTo(2);
		} finally {
			jdbcTemplate.update("DELETE FROM room_participations WHERE room_id = ?", id);
			jdbcTemplate.update("DELETE FROM room_activity_logs WHERE room_id = ?", id);
			jdbcTemplate.update("DELETE FROM room_notices WHERE room_id = ?", id);
			jdbcTemplate.update("DELETE FROM room_members WHERE room_id = ?", id);
			jdbcTemplate.update("DELETE FROM study_rooms WHERE id = ?", id);
		}
	}

	// ------------------------------------------------------------
	// 2. 활동과 회원 정리
	// ------------------------------------------------------------

	/** 1. 보관 기한 90일의 경계값 보존 확인 */
	@Test
	void activityCleanupKeepsExactlyNinetyDayOldLog() throws Exception {
		var actor = user();
		String id = postRoom(cookie(actor), """
				{"requestKey":"%s","name":"보관 기간 확인","category":"CODING","goalMinutes":120}
				""".formatted(UUID.randomUUID()), 201).path("data").path("id").asText();
		Instant original = testClock.instant();
		Instant cutoff = Instant.parse("2000-01-01T18:30:00Z");
		try {
			jdbcTemplate.update("""
					INSERT INTO room_activity_logs (id, room_id, user_id, type, created_at)
					VALUES (UUID(), ?, ?, 'JOINED', '2000-01-01 18:29:59.999999'),
					       (UUID(), ?, ?, 'LEFT', '2000-01-01 18:30:00.000000'),
					       (UUID(), ?, ?, 'SHARE_ON', '2000-01-01 18:30:00.000001')
					""", id, actor.getId().toString(), id, actor.getId().toString(), id, actor.getId().toString());
			testClock.set(cutoff.plus(90, ChronoUnit.DAYS));
			roomActivityCleanup.deleteExpired();
			assertThat(jdbcTemplate.queryForList("""
					SELECT type FROM room_activity_logs WHERE room_id = ? AND type IN ('JOINED', 'LEFT', 'SHARE_ON')
					ORDER BY created_at
					""", String.class, id)).containsExactly("LEFT", "SHARE_ON");
		} finally {
			testClock.set(original);
			jdbcTemplate.update("DELETE FROM room_activity_logs WHERE room_id = ?", id);
			jdbcTemplate.update("DELETE FROM room_members WHERE room_id = ?", id);
			jdbcTemplate.update("DELETE FROM study_rooms WHERE id = ?", id);
		}
	}

	/** 1. 미접속 방장 위임 시 오프라인 후보의 최근 활동 반영 확인 */
	@Test
	void delegatesInactiveHostToRecentMemberIncludingOfflineSeats() throws Exception {
		var host = user();
		var recent = user();
		var older = user();
		String owner = cookie(host);
		String guest = cookie(recent);
		String oldGuest = cookie(older);
		String request = """
				{"requestKey":"%s","name":"위임 확인","category":"CODING","goalMinutes":120}
				""";
		String transferable = postRoom(owner, request.formatted(UUID.randomUUID()), 201).path("data").path("id").asText();
		String exact = postRoom(owner, request.formatted(UUID.randomUUID()), 201).path("data").path("id").asText();
		String withoutCandidate = postRoom(owner, request.formatted(UUID.randomUUID()), 201).path("data").path("id").asText();
		Instant original = testClock.instant();
		try {
			String join = "/api/rooms/" + transferable + "/participations";
			post(guest, join, "{\"nickname\":\"최근 멤버\"}", 200);
			post(oldGuest, join, "{\"nickname\":\"오래된 멤버\"}", 200);
			assertThat(send("DELETE", guest, join + "/me", "").statusCode()).isEqualTo(204);
			post(guest, "/api/rooms/" + exact + "/participations", "{\"nickname\":\"최근 멤버\"}", 200);

			String ownerId = host.getId().toString();
			String recentId = recent.getId().toString();
			jdbcTemplate.update("""
					UPDATE room_members SET last_entered_at = '2000-01-01 18:39:59.999999'
					WHERE (user_id = ? AND room_id IN (?, ?)) OR (user_id = ? AND room_id = ?)
					""", ownerId, transferable, withoutCandidate, older.getId().toString(), transferable);
			jdbcTemplate.update("""
					UPDATE room_members SET last_entered_at = '2000-01-01 18:40:00.000000'
					WHERE (user_id = ? AND room_id = ?) OR (user_id = ? AND room_id IN (?, ?))
					""", ownerId, exact, recentId, transferable, exact);
			testClock.set(Instant.parse("2000-01-01T18:40:00Z").plus(30, ChronoUnit.DAYS));
			roomInactiveHostJob.delegate();
			assertThat(get("/api/rooms/" + transferable + "/entry", guest, 200).path("data")
					.path("owned").asBoolean()).isTrue();
			assertThat(jdbcTemplate.queryForList("""
					SELECT host_id FROM study_rooms WHERE id IN (?, ?)
					""", String.class, exact, withoutCandidate)).containsExactly(ownerId, ownerId);
			assertThat(jdbcTemplate.queryForObject("""
					SELECT JSON_UNQUOTE(JSON_EXTRACT(payload, '$.reason')) FROM room_activity_logs
					WHERE room_id = ? AND type = 'HOST_CHANGED'
					""", String.class, transferable)).isEqualTo("INACTIVE");
		} finally {
			testClock.set(original);
			for (String id : java.util.List.of(transferable, exact, withoutCandidate)) {
				jdbcTemplate.update("DELETE FROM room_participations WHERE room_id = ?", id);
				jdbcTemplate.update("DELETE FROM room_activity_logs WHERE room_id = ?", id);
				jdbcTemplate.update("DELETE FROM room_members WHERE room_id = ?", id);
				jdbcTemplate.update("DELETE FROM study_rooms WHERE id = ?", id);
			}
		}
	}

	/** 1. 탈퇴 후 멤버십 종료와 공유 기록 보존 확인 */
	@Test
	void withdrawalEndsAllMembershipsAndPurgeKeepsSharedRoomRecords() throws Exception {
		var leaving = user();
		var staying = user();
		String actor = cookie(leaving);
		String survivor = cookie(staying);
		String request = """
				{"requestKey":"%s","name":"탈퇴 확인","category":"CODING","goalMinutes":120,"firstNotice":"유지할 공지"}
				""";
		String owned = postRoom(actor, request.formatted(UUID.randomUUID()), 201).path("data").path("id").asText();
		String solo = postRoom(actor, request.formatted(UUID.randomUUID()), 201).path("data").path("id").asText();
		String guestRoom = postRoom(survivor, request.formatted(UUID.randomUUID()), 201).path("data").path("id").asText();
		WebSocket socket = null;
		try {
			String guestPath = "/api/rooms/" + guestRoom;
			post(actor, guestPath + "/participations", "{\"nickname\":\"탈퇴할 멤버\"}", 200);
			String guestNotice = get(guestPath + "/notices", actor, 200).path("data").path("notices")
					.get(0).path("id").asText();
			post(actor, guestPath + "/notices/" + guestNotice + "/replies",
					"{\"text\":\"보존할 답변\"}", 201);
			assertThat(send("DELETE", actor, guestPath + "/participations/me", "").statusCode()).isEqualTo(204);

			String ownedPath = "/api/rooms/" + owned;
			post(survivor, ownedPath + "/participations", "{\"nickname\":\"남을 멤버\"}", 200);
			String presenceId = post(actor, ownedPath + "/participations", "{}", 200)
					.path("data").path("participationId").asText();
			var inbox = new SocketInbox();
			socket = connectSocket(actor, owned, presenceId, inbox);
			inbox.next("hello");

			assertThat(send("DELETE", actor, "/api/users/me", "").statusCode()).isEqualTo(204);
			get("/api/rooms", actor, 401);
			String userId = leaving.getId().toString();
			assertThat(jdbcTemplate.queryForList("""
					SELECT leave_reason FROM room_members WHERE user_id = ?
					""", String.class, userId)).containsExactly("WITHDRAWN", "WITHDRAWN", "WITHDRAWN");
			assertThat(jdbcTemplate.queryForObject("SELECT leave_reason FROM room_participations WHERE id = ?",
					String.class, presenceId)).isEqualTo("WITHDRAWN");
			assertThat(inbox.closed.get(5, TimeUnit.SECONDS)).isEqualTo(1008);
			assertThat(get(ownedPath + "/entry", survivor, 200).path("data").path("owned").asBoolean()).isTrue();
			assertThat(jdbcTemplate.queryForObject("SELECT status FROM study_rooms WHERE id = ?",
					String.class, solo)).isEqualTo("CLOSED");
			assertThat(jdbcTemplate.queryForObject("""
					SELECT JSON_UNQUOTE(JSON_EXTRACT(payload, '$.reason')) FROM room_activity_logs
					WHERE room_id = ? AND type = 'HOST_CHANGED'
					""", String.class, owned)).isEqualTo("WITHDRAWN");

			assertThat(accountPurgeService.purgeWithdrawn(leaving.getId(),
					testClock.instant().truncatedTo(ChronoUnit.MICROS))).isTrue();
			assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM users WHERE id = ?",
					Integer.class, userId)).isZero();
			assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM room_members WHERE user_id = ?",
					Integer.class, userId)).isZero();
			assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM room_participations WHERE user_id = ?",
					Integer.class, userId)).isZero();
			var notice = get(ownedPath + "/notices", survivor, 200).path("data").path("notices").get(0);
			assertThat(notice.path("text").asText()).isEqualTo("유지할 공지");
			assertThat(notice.path("author").asText()).isEqualTo("탈퇴한 멤버");
			var reply = get(guestPath + "/notices", survivor, 200).path("data").path("notices").get(0)
					.path("replies").get(0);
			assertThat(reply.path("text").asText()).isEqualTo("보존할 답변");
			assertThat(reply.path("author").asText()).isEqualTo("탈퇴한 멤버");
			assertThat(jdbcTemplate.queryForObject("""
					SELECT COUNT(*) FROM room_activity_logs WHERE room_id = ? AND user_id IS NULL AND type = 'HOST_CHANGED'
					""", Integer.class, owned)).isEqualTo(1);
		} finally {
			if (socket != null) socket.abort();
			for (String id : java.util.List.of(owned, solo, guestRoom)) {
				jdbcTemplate.update("DELETE FROM room_participations WHERE room_id = ?", id);
				jdbcTemplate.update("DELETE FROM room_activity_logs WHERE room_id = ?", id);
				jdbcTemplate.update("DELETE FROM room_notices WHERE room_id = ?", id);
				jdbcTemplate.update("DELETE FROM room_members WHERE room_id = ?", id);
				jdbcTemplate.update("DELETE FROM study_rooms WHERE id = ?", id);
			}
		}
	}

	/** 1. 후임 계정 잠금 중 탈퇴 경합과 재시도 확인 */
	@Test
	void concurrentWithdrawalsRetryWhenSuccessorsAccountIsLocked() throws Exception {
		String hostCookie = cookie(user());
		var guest = user();
		String guestCookie = cookie(guest);
		String id = postRoom(hostCookie, """
				{"requestKey":"%s","name":"동시 탈퇴 확인","category":"CODING","goalMinutes":120}
				""".formatted(UUID.randomUUID()), 201).path("data").path("id").asText();
		String path = "/api/rooms/" + id;
		post(guestCookie, path + "/participations", "{\"nickname\":\"나갈 멤버\"}", 200);
		try (var executor = Executors.newVirtualThreadPerTaskExecutor();
				var lock = jdbcTemplate.getDataSource().getConnection()) {
			lock.setAutoCommit(false);
			try (var query = lock.prepareStatement("SELECT id FROM users WHERE id = ? FOR UPDATE")) {
				query.setString(1, guest.getId().toString());
				try (var row = query.executeQuery()) {
					assertThat(row.next()).isTrue();
				}
			}
			var host = executor.submit(() -> send("DELETE", hostCookie, "/api/users/me", "").statusCode());
			assertThatThrownBy(() -> host.get(180, TimeUnit.MILLISECONDS)).isInstanceOf(TimeoutException.class);
			var member = executor.submit(() -> send("DELETE", guestCookie, "/api/users/me", "").statusCode());
			lock.commit();
			assertThat(host.get(6, TimeUnit.SECONDS)).isEqualTo(204);
			assertThat(member.get(6, TimeUnit.SECONDS)).isEqualTo(204);
			assertThat(jdbcTemplate.queryForObject("SELECT status FROM study_rooms WHERE id = ?",
					String.class, id)).isEqualTo("CLOSED");
			assertThat(jdbcTemplate.queryForList("SELECT leave_reason FROM room_members WHERE room_id = ?",
					String.class, id)).containsExactly("WITHDRAWN", "WITHDRAWN");
		} finally {
			jdbcTemplate.update("DELETE FROM room_participations WHERE room_id = ?", id);
			jdbcTemplate.update("DELETE FROM room_activity_logs WHERE room_id = ?", id);
			jdbcTemplate.update("DELETE FROM room_members WHERE room_id = ?", id);
			jdbcTemplate.update("DELETE FROM study_rooms WHERE id = ?", id);
		}
	}

	// ------------------------------------------------------------
	// 3. 입장과 퇴장
	// ------------------------------------------------------------

	/** 1. 암호·정원 검증과 매 입장 동의 시각 확인 */
	@Test
	void checksPasswordAndCapacityAndStoresConsentPerEntry() throws Exception {
		var host = user();
		var guest = user();
		var visitor = user();
		String hostCookie = cookie(host);
		String guestCookie = cookie(guest);
		String visitorCookie = cookie(visitor);
		String roomId = postRoom(hostCookie, """
				{"requestKey":"%s","name":"합동방","category":"CODING","goalMinutes":180,"capacity":2,
				 "password":"0042","nicknameRule":"과목 붙이기"}
				""".formatted(UUID.randomUUID()), 201).path("data").path("id").asText();
		String entry = "/api/rooms/" + roomId + "/entry";
		String join = "/api/rooms/" + roomId + "/participations";
		try {
			var summary = get(entry, guestCookie, 200).path("data");
			assertThat(summary.path("nicknameRule").asText()).isEqualTo("과목 붙이기");
			assertThat(summary.path("passwordRequired").asBoolean()).isTrue();
			assertThat(get(entry, hostCookie, 200).path("data").path("passwordRequired").asBoolean()).isFalse();

			String camera = """
					{"nickname":"도전자","password":"0042","displayMode":"CAMERA","petLook":"WHITE","videoAgreed":true}
					""";
			var wrongPassword = post(guestCookie, join, camera.replace("0042", "4477"), 403);
			assertThat(wrongPassword.path("error").path("code").asText()).isEqualTo("ROOM_PASSWORD_MISMATCH");
			var noConsent = post(guestCookie, join, camera.replace("true", "false"), 400);
			assertThat(noConsent.path("error").path("code").asText()).isEqualTo("ROOM_VIDEO_CONSENT_REQUIRED");
			var joined = post(guestCookie, join, camera, 200).path("data");
			String participationId = joined.path("participationId").asText();
			assertThat(joined.path("displayMode").asText()).isEqualTo("CAMERA");
			assertThat(post(guestCookie, join, "{}", 200).path("data").path("participationId").asText())
					.isEqualTo(participationId);
			assertThat(jdbcTemplate.queryForObject("""
					SELECT video_consented_at IS NOT NULL FROM room_participations WHERE id = ?
					""", Boolean.class, participationId)).isTrue();
			assertThat(post(visitorCookie, join, camera.replace("도전자", "새 사람"), 409)
					.path("error").path("code").asText()).isEqualTo("ROOM_FULL");
		} finally {
			jdbcTemplate.update("DELETE FROM room_participations WHERE room_id = ?", roomId);
			jdbcTemplate.update("DELETE FROM room_activity_logs WHERE room_id = ?", roomId);
			jdbcTemplate.update("DELETE FROM room_notices WHERE room_id = ?", roomId);
			jdbcTemplate.update("DELETE FROM room_members WHERE room_id = ?", roomId);
			jdbcTemplate.update("DELETE FROM study_rooms WHERE id = ?", roomId);
		}
	}

	/** 1. 마지막 좌석 동시 입장 시 한 명만 등록되는지 확인 */
	@Test
	void onlyOneConcurrentRequestGetsTheLastMemberSeat() throws Exception {
		var host = user();
		String hostCookie = cookie(host);
		String firstGuest = cookie(user());
		String secondGuest = cookie(user());
		String roomId = postRoom(hostCookie, """
				{"requestKey":"%s","name":"두 자리","category":"CODING","goalMinutes":120,"capacity":2}
				""".formatted(UUID.randomUUID()), 201).path("data").path("id").asText();
		String join = "/api/rooms/" + roomId + "/participations";
		try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
			var start = new CountDownLatch(1);
			var first = executor.submit(() -> {
				start.await();
				return postRaw(firstGuest, join, "{\"nickname\":\"첫 지원\"}").statusCode();
			});
			var second = executor.submit(() -> {
				start.await();
				return postRaw(secondGuest, join, "{\"nickname\":\"둘 지원\"}").statusCode();
			});
			start.countDown();
			assertThat(java.util.List.of(first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS)))
					.containsExactlyInAnyOrder(200, 409);
			assertThat(get("/api/rooms/" + roomId + "/entry", hostCookie, 200)
					.path("data").path("room").path("memberCount").asInt()).isEqualTo(2);
		} finally {
			jdbcTemplate.update("DELETE FROM room_participations WHERE room_id = ?", roomId);
			jdbcTemplate.update("DELETE FROM room_activity_logs WHERE room_id = ?", roomId);
			jdbcTemplate.update("DELETE FROM room_members WHERE room_id = ?", roomId);
			jdbcTemplate.update("DELETE FROM study_rooms WHERE id = ?", roomId);
		}
	}

	/** 1. 입장 권한과 한국 자정 기준 순공 계산 검증 */
	@Test
	void snapshotRequiresPresenceAndClipsFocusAtKoreanMidnight() throws Exception {
		var host = user();
		var other = user();
		String hostCookie = cookie(host);
		String otherCookie = cookie(other);
		String roomId = postRoom(hostCookie, """
				{"requestKey":"%s","name":"자정 방","category":"CODING","goalMinutes":120,
				 "description":"소개","firstNotice":"고정 공지"}
				""".formatted(UUID.randomUUID()), 201).path("data").path("id").asText();
		String path = "/api/rooms/" + roomId;
		Instant original = testClock.instant();
		try {
			get(path, otherCookie, 404);
			testClock.set(Instant.parse("2026-12-10T18:00:00Z"));
			post(hostCookie, path + "/participations", "{}", 200);
			var start = Instant.parse("2026-12-10T14:00:00Z");
			var end = Instant.parse("2026-12-10T17:00:00Z");
			UUID finished = session(host, 1, "ENDED", start, end);
			segment(finished, 1, "FOCUS", start, end);
			var active = session(host, 2, "ACTIVE", end, null);
			jdbcTemplate.update("UPDATE focus_sessions SET last_seen_at = ? WHERE id = ?", utc(testClock.instant()), active.toString());
			jdbcTemplate.update("""
					INSERT INTO session_events (id, session_id, event_id, seq, type, source, occurred_at, created_at)
					VALUES (UUID(), ?, UUID(), 1, 'START', 'USER', ?, ?)
					""", active.toString(), utc(end), utc(end));

			var data = get(path, hostCookie, 200).path("data");
			assertThat(data.path("pinnedNotice").asText()).isEqualTo("고정 공지");
			assertThat(data.path("studyingCount").asInt()).isEqualTo(1);
			assertThat(data.path("achievedCount").asInt()).isEqualTo(1);
			var seat = data.path("seats").get(0);
			assertThat(seat.path("todaySeconds").asLong()).isEqualTo(10800);
			testClock.set(testClock.instant().plusSeconds(7));
			assertThat(get(path, hostCookie, 200).path("data").path("seats").get(0)
					.path("todaySeconds").asLong()).isEqualTo(10807);
			testClock.set(original.plusSeconds(1));
			post(hostCookie, path + "/notices", "{\"text\":\"새 소식\"}", 201);
			assertThat(get(path, hostCookie, 200).path("data").path("latestNotice").asText()).isEqualTo("새 소식");
			assertThat(seat.path("state").asText()).isEqualTo("STUDYING");
			assertThat(seat.path("me").asBoolean()).isTrue();
		} finally {
			testClock.set(original);
			jdbcTemplate.update("DELETE FROM room_participations WHERE room_id = ?", roomId);
			jdbcTemplate.update("DELETE FROM room_activity_logs WHERE room_id = ?", roomId);
			jdbcTemplate.update("DELETE FROM room_notices WHERE room_id = ?", roomId);
			jdbcTemplate.update("DELETE FROM room_members WHERE room_id = ?", roomId);
			jdbcTemplate.update("DELETE FROM study_rooms WHERE id = ?", roomId);
		}
	}

	/** 1. 활성 멤버에게 중복 없이 위임되는지 검증 */
	@Test
	void hostCanTransferOnceToAnActiveMember() throws Exception {
		var host = user();
		String hostCookie = cookie(host);
		String guestCookie = cookie(user());
		String roomId = postRoom(hostCookie, """
				{"requestKey":"%s","name":"위임 방","category":"CODING","goalMinutes":120}
				""".formatted(UUID.randomUUID()), 201).path("data").path("id").asText();
		String path = "/api/rooms/" + roomId;
		try {
			post(hostCookie, path + "/participations", "{}", 200);
			var guest = post(guestCookie, path + "/participations", "{\"nickname\":\"다음 방장\"}", 200)
					.path("data").path("entry").path("member");
			String transfer = """
					{"memberId":"%s","version":0}
					""".formatted(guest.path("id").asText());
			assertThat(write("PUT", guestCookie, path + "/host", transfer, 403)
					.path("error").path("code").asText()).isEqualTo("ROOM_HOST_REQUIRED");
			assertThat(write("PUT", hostCookie, path + "/host", transfer.replace("\"version\":0", "\"version\":1"), 409)
					.path("error").path("code").asText()).isEqualTo("CONCURRENT_MODIFICATION");
			write("PUT", hostCookie, path + "/host", transfer, 200);
			assertThat(get(path, hostCookie, 200).path("data").path("hostNickname").asText())
					.isEqualTo("다음 방장");
			assertThat(write("PUT", hostCookie, path + "/host", transfer, 403)
					.path("error").path("code").asText()).isEqualTo("ROOM_HOST_REQUIRED");
			assertThat(jdbcTemplate.queryForObject("""
					SELECT COUNT(*) FROM room_activity_logs WHERE room_id = ? AND type = 'HOST_CHANGED'
					""", Integer.class, roomId)).isEqualTo(1);
		} finally {
			jdbcTemplate.update("DELETE FROM room_participations WHERE room_id = ?", roomId);
			jdbcTemplate.update("DELETE FROM room_activity_logs WHERE room_id = ?", roomId);
			jdbcTemplate.update("DELETE FROM room_members WHERE room_id = ?", roomId);
			jdbcTemplate.update("DELETE FROM study_rooms WHERE id = ?", roomId);
		}
	}

	/** 1. 퇴장 후 멤버 유지와 탈퇴 후 마지막 방 폐쇄 확인 */
	@Test
	void exitKeepsMembershipWhileQuitFreesSeatAndClosesEmptyRoom() throws Exception {
		var host = user();
		String hostCookie = cookie(host);
		String guestCookie = cookie(user());
		String roomId = postRoom(hostCookie, """
				{"requestKey":"%s","name":"나가기 방","category":"CODING","goalMinutes":120,
				 "capacity":2,"password":"0042"}
				""".formatted(UUID.randomUUID()), 201).path("data").path("id").asText();
		String path = "/api/rooms/" + roomId;
		try {
			var first = post(hostCookie, path + "/participations", "{}", 200).path("data");
			post(guestCookie, path + "/participations", "{\"nickname\":\"손님\",\"password\":\"0042\"}", 200);

			assertThat(send("DELETE", hostCookie, path + "/participations/me", "").statusCode()).isEqualTo(204);
			var afterExit = get(path + "/entry", hostCookie, 200).path("data");
			assertThat(afterExit.path("room").path("memberCount").asInt()).isEqualTo(2);
			var again = post(hostCookie, path + "/participations", "{}", 200).path("data");
			assertThat(again.path("participationId").asText()).isNotEqualTo(first.path("participationId").asText());
			assertThat(again.path("entry").path("member").path("id").asText())
					.isEqualTo(first.path("entry").path("member").path("id").asText());

			assertThat(write("DELETE", hostCookie, path + "/members/me", "", 409).path("error").path("code").asText())
					.isEqualTo("ROOM_HOST_TRANSFER_REQUIRED");
			assertThat(send("DELETE", guestCookie, path + "/members/me", "").statusCode()).isEqualTo(204);
			assertThat(get(path + "/entry", guestCookie, 200).path("data").path("passwordRequired").asBoolean()).isTrue();
			assertThat(send("DELETE", hostCookie, path + "/members/me", "").statusCode()).isEqualTo(204);
			assertThat(send("DELETE", hostCookie, path + "/members/me", "").statusCode()).isEqualTo(204);
			assertThat(get(path + "/entry", hostCookie, 409).path("error").path("code").asText()).isEqualTo("ROOM_CLOSED");
		} finally {
			jdbcTemplate.update("DELETE FROM room_participations WHERE room_id = ?", roomId);
			jdbcTemplate.update("DELETE FROM room_activity_logs WHERE room_id = ?", roomId);
			jdbcTemplate.update("DELETE FROM room_members WHERE room_id = ?", roomId);
			jdbcTemplate.update("DELETE FROM study_rooms WHERE id = ?", roomId);
		}
	}

	// ------------------------------------------------------------
	// 4. 연결 및 방 운영
	// ------------------------------------------------------------

	/** 1. 같은 방의 동의한 참여자 사이에서만 신호 중계 확인 */
	@Test
	void websocketRelaysOnlyBetweenConsentingRoomPeers() throws Exception {
		String hostCookie = cookie(user());
		String guestCookie = cookie(user());
		String petCookie = cookie(user());
		String roomId = postRoom(hostCookie, """
				{"requestKey":"%s","name":"영상 검증","category":"CODING","goalMinutes":120}
				""".formatted(UUID.randomUUID()), 201).path("data").path("id").asText();
		String join = "/api/rooms/" + roomId + "/participations";
		var host = new SocketInbox();
		var guest = new SocketInbox();
		var pet = new SocketInbox();
		WebSocket hostSocket = null, guestSocket = null, petSocket = null;
		try {
			String camera = "{\"displayMode\":\"CAMERA\",\"videoAgreed\":true}";
			var hostEntry = post(hostCookie, join, camera, 200).path("data");
			var guestEntry = post(guestCookie, join, camera, 200).path("data");
			var petEntry = post(petCookie, join, "{}", 200).path("data");
			String guestEntryId = guestEntry.path("participationId").asText();
			org.assertj.core.api.Assertions.assertThatThrownBy(() -> connectSocket(petCookie, roomId, guestEntryId, new SocketInbox()))
					.hasCauseInstanceOf(WebSocketHandshakeException.class);
			hostSocket = connectSocket(hostCookie, roomId, hostEntry.path("participationId").asText(), host);
			guestSocket = connectSocket(guestCookie, roomId, guestEntryId, guest);
			petSocket = connectSocket(petCookie, roomId, petEntry.path("participationId").asText(), pet);
			String hostMember = host.next("hello").path("memberId").asText();
			String guestMember = guest.next("hello").path("memberId").asText();
			String petMember = pet.next("hello").path("memberId").asText();
			hostSocket.sendText("{\"type\":\"camera\",\"enabled\":true}", true).join();
			guestSocket.sendText("{\"type\":\"camera\",\"enabled\":true}", true).join();
			while (host.next("peers").path("members").size() != 2) {
				// Wait until both camera sockets have announced their readiness.
			}
			String message = """
					{"type":"signal","to":"%s","payload":{"description":{"type":"offer","sdp":"test-offer"}}}
					""".formatted(guestMember);
			petSocket.sendText(message, true).join();
			org.assertj.core.api.Assertions.assertThat(pet.next("error").path("code").asText()).isEqualTo("CAMERA_REQUIRED");
			hostSocket.sendText(message.replace(guestMember, petMember), true).join();
			assertThat(pet.next("signal").path("from").asText()).isEqualTo(hostMember);
			petSocket.sendText("""
					{"type":"signal","receiving":true,"to":"%s","payload":{"description":{"type":"answer","sdp":"a=recvonly"}}}
					""".formatted(hostMember), true).join();
			assertThat(host.next("signal").path("from").asText()).isEqualTo(petMember);
			hostSocket.sendText(message, true).join();
			var signal = guest.next("signal");
			assertThat(signal.path("from").asText()).isEqualTo(hostMember);
			assertThat(signal.path("payload").path("description").path("sdp").asText()).isEqualTo("test-offer");
		} finally {
			if (hostSocket != null) hostSocket.abort();
			if (guestSocket != null) guestSocket.abort();
			if (petSocket != null) petSocket.abort();
			jdbcTemplate.update("DELETE FROM room_participations WHERE room_id = ?", roomId);
			jdbcTemplate.update("DELETE FROM room_activity_logs WHERE room_id = ?", roomId);
			jdbcTemplate.update("DELETE FROM room_members WHERE room_id = ?", roomId);
			jdbcTemplate.update("DELETE FROM study_rooms WHERE id = ?", roomId);
		}
	}

	/** 1. 재연결 만료 시 참여만 종료되고 멤버십 유지 확인 */
	@Test
	void roomSocketReconnectRetainsMembershipAndExpiresOnlyTheEntry() throws Exception {
		String hostCookie = cookie(user());
		String guestCookie = cookie(user());
		String roomId = postRoom(hostCookie, """
				{"requestKey":"%s","name":"접속 복구","category":"CODING","goalMinutes":120}
				""".formatted(UUID.randomUUID()), 201).path("data").path("id").asText();
		String room = "/api/rooms/" + roomId;
		var now = testClock.instant();
		WebSocket initial = null, restored = null, watcher = null;
		try {
			var first = post(hostCookie, room + "/participations", "{}", 200).path("data");
			var guest = post(guestCookie, room + "/participations", "{}", 200).path("data");
			String participation = first.path("participationId").asText();
			String member = first.path("entry").path("member").path("id").asText();
			var watch = new SocketInbox();
			watcher = connectSocket(guestCookie, roomId, guest.path("participationId").asText(), watch);
			var host = new SocketInbox();
			initial = connectSocket(hostCookie, roomId, participation, host);
			host.next("hello");

			initial.sendClose(WebSocket.NORMAL_CLOSURE, "test").join();
			watch.nextMatching(message -> message.path("disconnecting").toString().contains(member));
			assertThat(get(room, guestCookie, 200).path("data").path("seats").toString()).contains("DISCONNECTING");

			testClock.set(now.plusSeconds(119));
			var recovered = new SocketInbox();
			restored = connectSocket(hostCookie, roomId, participation, recovered);
			recovered.next("hello");
			assertThat(get(room + "/entry", hostCookie, 200).path("data").path("member").path("id").asText())
					.isEqualTo(member);
			assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM room_activity_logs WHERE room_id = ? AND type = 'RECONNECTED'",
					Integer.class, roomId)).isEqualTo(1);

			restored.sendClose(WebSocket.NORMAL_CLOSURE, "test").join();
			watch.nextMatching(message -> message.path("disconnecting").toString().contains(member));
			testClock.set(now.plusSeconds(239));
			roomSignals.checkActiveSockets();
			assertThat(jdbcTemplate.queryForObject("SELECT leave_reason FROM room_participations WHERE id = ?",
					String.class, participation)).isEqualTo("DISCONNECTED");
			assertThat(get(room, hostCookie, 404).path("success").asBoolean()).isFalse();

			var newEntry = post(hostCookie, room + "/participations", "{}", 200).path("data");
			assertThat(newEntry.path("participationId").asText()).isNotEqualTo(participation);
			assertThat(newEntry.path("entry").path("member").path("id").asText()).isEqualTo(member);
			assertThat(newEntry.path("entry").path("owned").asBoolean()).isTrue();
			assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM room_activity_logs WHERE room_id = ? AND type = 'RECONNECTED'",
					Integer.class, roomId)).isEqualTo(2);
		} finally {
			testClock.set(now);
			if (initial != null) initial.abort();
			if (restored != null) restored.abort();
			if (watcher != null) watcher.abort();
			jdbcTemplate.update("DELETE FROM room_participations WHERE room_id = ?", roomId);
			jdbcTemplate.update("DELETE FROM room_activity_logs WHERE room_id = ?", roomId);
			jdbcTemplate.update("DELETE FROM room_members WHERE room_id = ?", roomId);
			jdbcTemplate.update("DELETE FROM study_rooms WHERE id = ?", roomId);
		}
	}

	/** 1. 방 활동 페이지 경계와 방 사이 정보 분리 확인 */
	@Test
	void activityHistoryUsesRoomNamesAndPaginatesWithoutExposingOtherRooms() throws Exception {
		String hostCookie = cookie(user());
		String outsiderCookie = cookie(user());
		var originalTime = testClock.instant();
		String roomId = postRoom(hostCookie, """
				{"requestKey":"%s","name":"활동 확인","category":"CODING","goalMinutes":120}
				""".formatted(UUID.randomUUID()), 201).path("data").path("id").asText();
		String path = "/api/rooms/" + roomId;
		try {
			testClock.set(originalTime.plusSeconds(1));
			post(hostCookie, path + "/participations", "{\"nickname\":\"방안이름\"}", 200);
			assertThat(get(path + "/activities", outsiderCookie, 404).path("success").asBoolean()).isFalse();
			var result = get(path + "/activities?size=1", hostCookie, 200).path("data");
			var newest = result.path("items").get(0);
			assertThat(newest.path("type").asText()).isEqualTo("JOINED");
			assertThat(newest.path("nickname").asText()).isEqualTo("방안이름");
			assertThat(newest.has("userId")).isFalse();
			var older = get(path + "/activities?size=1&beforeId=" + result.path("nextBeforeId").asText(),
					hostCookie, 200).path("data");
			assertThat(older.path("items").get(0).path("type").asText()).isEqualTo("ROOM_CREATED");
			assertThat(older.path("nextBeforeId").asText("")).isEmpty();
		} finally {
			testClock.set(originalTime);
			jdbcTemplate.update("DELETE FROM room_participations WHERE room_id = ?", roomId);
			jdbcTemplate.update("DELETE FROM room_activity_logs WHERE room_id = ?", roomId);
			jdbcTemplate.update("DELETE FROM room_members WHERE room_id = ?", roomId);
			jdbcTemplate.update("DELETE FROM study_rooms WHERE id = ?", roomId);
		}
	}

	/** 1. 방 설정 변경 후 기존 멤버십 유효성 확인 */
	@Test
	void hostCanUpdateSettingsWithoutInvalidatingExistingMembers() throws Exception {
		String hostCookie = cookie(user());
		String guestCookie = cookie(user());
		String otherCookie = cookie(user());
		String roomId = postRoom(hostCookie, """
				{"requestKey":"%s","name":"설정 전","category":"CODING","goalMinutes":120,"capacity":3,"password":"0246"}
				""".formatted(UUID.randomUUID()), 201).path("data").path("id").asText();
		String path = "/api/rooms/" + roomId;
		try {
			post(hostCookie, path + "/participations", "{}", 200);
			post(guestCookie, path + "/participations", "{\"nickname\":\"첫손님\",\"password\":\"0246\"}", 200);
			post(otherCookie, path + "/participations", "{\"nickname\":\"둘손님\",\"password\":\"0246\"}", 200);
			String originalHash = jdbcTemplate.queryForObject("SELECT password_hash FROM study_rooms WHERE id = ?", String.class, roomId);
			String settings = """
					{"name":"설정 후","category":"LANGUAGE","goalMinutes":180,"capacity":4,
					"description":"새 소개","nicknameRule":"시간 표시","passwordAction":"KEEP","version":0}
					""";
			write("PATCH", guestCookie, path, settings, 403);
			assertThat(write("PATCH", hostCookie, path, settings.replace("\"capacity\":4", "\"capacity\":2"), 409)
					.path("error").path("code").asText()).isEqualTo("ROOM_CAPACITY_BELOW_MEMBERS");
			var updated = write("PATCH", hostCookie, path, settings, 200).path("data");
			assertThat(updated.path("name").asText()).isEqualTo("설정 후");
			assertThat(updated.path("category").asText()).isEqualTo("LANGUAGE");
			assertThat(jdbcTemplate.queryForObject("SELECT password_hash FROM study_rooms WHERE id = ?", String.class, roomId))
					.isEqualTo(originalHash);
			assertThat(write("PATCH", hostCookie, path, settings, 409).path("error").path("code").asText())
					.isEqualTo("CONCURRENT_MODIFICATION");
			String changedPassword = settings.replace("\"passwordAction\":\"KEEP\"", "\"passwordAction\":\"SET\",\"password\":\"0042\"")
					.replace("\"version\":0", "\"version\":1");
			write("PATCH", hostCookie, path, changedPassword, 200);
			assertThat(get(path + "/entry", guestCookie, 200).path("data").path("passwordRequired").asBoolean()).isFalse();
			assertThat(get(path, hostCookie, 200).path("data").path("nicknameRule").asText()).isEqualTo("시간 표시");
			assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM room_activity_logs WHERE room_id = ? AND type = 'ROOM_UPDATED'",
					Integer.class, roomId)).isEqualTo(2);
		} finally {
			jdbcTemplate.update("DELETE FROM room_participations WHERE room_id = ?", roomId);
			jdbcTemplate.update("DELETE FROM room_activity_logs WHERE room_id = ?", roomId);
			jdbcTemplate.update("DELETE FROM room_members WHERE room_id = ?", roomId);
			jdbcTemplate.update("DELETE FROM study_rooms WHERE id = ?", roomId);
		}
	}

	/** 1. 영물 변경 시 입장 유지와 카메라 권한 회수 확인 */
	@Test
	void seatSettingsKeepTheEntryAndRevokeCameraWhenMovingToAPet() throws Exception {
		String hostCookie = cookie(user());
		String guestCookie = cookie(user());
		String roomId = postRoom(hostCookie, """
				{"requestKey":"%s","name":"자리 설정","category":"CODING","goalMinutes":120,"password":"2468"}
				""".formatted(UUID.randomUUID()), 201).path("data").path("id").asText();
		String path = "/api/rooms/" + roomId;
		try {
			post(hostCookie, path + "/participations", "{}", 200);
			var joined = post(guestCookie, path + "/participations", """
					{"nickname":"편집전","password":"2468","displayMode":"CAMERA","videoAgreed":true}
					""", 200).path("data");
			String participationId = joined.path("participationId").asText();
			String settings = """
					{"participationId":"%s","version":0,"nickname":"편집후","statusMessage":"문제 풀이 중",
					 "displayMode":"PET","petLook":"GOLD","videoAgreed":false}
					""".formatted(participationId);
			String seat = path + "/members/me";
			var result = write("PATCH", guestCookie, seat, settings, 200).path("data");
			assertThat(result.path("participationId").asText()).isEqualTo(participationId);
			assertThat(result.path("displayMode").asText()).isEqualTo("PET");
			assertThat(result.path("entry").path("member").path("nickname").asText()).isEqualTo("편집후");
			assertThat(jdbcTemplate.queryForObject("SELECT video_consented_at IS NULL FROM room_participations WHERE id = ?",
					Boolean.class, participationId)).isTrue();
			assertThat(write("PATCH", guestCookie, seat, settings, 409).path("error").path("code").asText())
					.isEqualTo("CONCURRENT_MODIFICATION");
			assertThat(get(path, hostCookie, 200).path("data").path("seats").toString()).contains("문제 풀이 중", "편집후");
		} finally {
			jdbcTemplate.update("DELETE FROM room_participations WHERE room_id = ?", roomId);
			jdbcTemplate.update("DELETE FROM room_activity_logs WHERE room_id = ?", roomId);
			jdbcTemplate.update("DELETE FROM room_members WHERE room_id = ?", roomId);
			jdbcTemplate.update("DELETE FROM study_rooms WHERE id = ?", roomId);
		}
	}

	// ------------------------------------------------------------
	// 5. 소켓과 요청 도우미
	// ------------------------------------------------------------

	/** 1. 로그인 쿠키와 입장 식별자를 담아 테스트 소켓 연결 */
	private WebSocket connectSocket(String cookie, String roomId, String participationId, SocketInbox inbox)
			throws Exception {
		return HttpClient.newHttpClient().newWebSocketBuilder().header("Cookie", cookie)
				.buildAsync(URI.create("ws://localhost:" + port + "/api/room-socket?roomId=" + roomId
						+ "&participationId=" + participationId), inbox).get(5, TimeUnit.SECONDS);
	}

	/** 테스트 소켓의 수신 메시지와 종료 상태 보관 */
	private static class SocketInbox implements WebSocket.Listener {
		private final LinkedBlockingQueue<JsonNode> messages = new LinkedBlockingQueue<>();
		private final StringBuilder packet = new StringBuilder();
		private final CompletableFuture<Integer> closed = new CompletableFuture<>();

		/** 1. 종료 상태 기록 후 완료 응답 반환 */
		@Override
		public java.util.concurrent.CompletionStage<?> onClose(WebSocket socket, int code, String reason) {
			closed.complete(code);
			return CompletableFuture.completedFuture(null);
		}

		/** 1. 수신 메시지 조각을 모아 마지막 조각에서 처리 */
		@Override
		public java.util.concurrent.CompletionStage<?> onText(WebSocket socket, CharSequence data, boolean last) {
			packet.append(data);
			if (last) {
				messages.add(JsonMapper.builder().build().readTree(packet.toString()));
				packet.setLength(0);
			}
			socket.request(1);
			return CompletableFuture.completedFuture(null);
		}

		/** 1. 지정한 유형의 메시지 대기 */
		JsonNode next(String type) throws InterruptedException {
			return nextMatching(message -> type.equals(message.path("type").asText()));
		}

		/** 1. 조건을 충족한 메시지를 반환하고 제한 시간 초과 시 테스트 실패 */
		JsonNode nextMatching(java.util.function.Predicate<JsonNode> test) throws InterruptedException {
			for (int i = 0; i < 12; i++) {
				var message = messages.poll(5, TimeUnit.SECONDS);
				if (message == null) break;
				if (test.test(message)) return message;
			}
			throw new AssertionError("No matching WebSocket message");
		}
	}

	/** 1. 지정한 방식으로 쓰기 요청 후 상태 검사 및 JSON 응답 반환 */
	private JsonNode write(String method, String cookie, String path, String body, int expectedStatus) throws Exception {
		var response = send(method, cookie, path, body);
		assertThat(response.statusCode()).as(response.body()).isEqualTo(expectedStatus);
		return JsonMapper.builder().build().readTree(response.body());
	}

	/** 1. 방 생성 주소에 요청 전송 후 결과 확인 */
	private JsonNode postRoom(String cookie, String body, int expectedStatus) throws Exception {
		return post(cookie, "/api/rooms", body, expectedStatus);
	}

	/** 1. 지정 주소에 등록 요청 후 예상 상태 검사 */
	private JsonNode post(String cookie, String path, String body, int expectedStatus) throws Exception {
		var response = postRaw(cookie, path, body);
		assertThat(response.statusCode()).as(response.body()).isEqualTo(expectedStatus);
		return JsonMapper.builder().build().readTree(response.body());
	}

	/** 1. 등록 요청의 원본 응답 반환 */
	private HttpResponse<String> postRaw(String cookie, String path, String body) throws Exception {
		return send("POST", cookie, path, body);
	}

	/** 1. 닫힌 소켓이면 무시, 전송 실패 시 연결 종료 */
	private HttpResponse<String> send(String method, String cookie, String path, String body) throws Exception {
		var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
				.header("Content-Type", "application/json")
				.header("Cookie", cookie)
				.method(method, HttpRequest.BodyPublishers.ofString(body)).build();
		return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
	}

	// ------------------------------------------------------------
	// 6. 방 목록
	// ------------------------------------------------------------

	/** 1. 비로그인 거부와 분류별 목록 필터 검증 */
	@Test
	void listRequiresLoginAndFiltersCategories() throws Exception {
		get("/api/rooms", null, 401);
		String cookie = cookie(user());

		var response = get("/api/rooms?category=CODING", cookie, 200);
		assertThat(response.path("data").path("rooms").isArray()).isTrue();
		assertThat(response.path("data").path("totalCount").asInt(-1)).isZero();
		get("/api/rooms?category=WRONG", cookie, 400);
	}

	/** 1. 비밀번호를 제외한 멤버와 집중 인원 표시 확인 */
	@Test
	void directoryShowsMemberAndFocusCountsWithoutPassword() throws Exception {
		var host = user();
		String roomId = UUID.randomUUID().toString();
		var now = testClock.instant();
		jdbcTemplate.update("""
				INSERT INTO study_rooms (id, host_id, name, category, goal_minutes, capacity, password_hash)
				VALUES (?, ?, '스터디', 'CODING', 180, 2, 'hash-fixture')
				""", roomId, host.getId().toString());
		try {
			jdbcTemplate.update("""
					INSERT INTO room_members (id, room_id, user_id, nickname, joined_at, last_entered_at)
					VALUES (?, ?, ?, ?, ?, ?)
					""", UUID.randomUUID().toString(), roomId, host.getId().toString(), host.getNickname(), utc(now), utc(now));
			jdbcTemplate.update("""
					INSERT INTO room_participations (id, room_id, user_id, joined_at)
					VALUES (?, ?, ?, ?)
					""", UUID.randomUUID().toString(), roomId, host.getId().toString(), utc(now));
			session(host, 1, "ACTIVE", now, null);

			String cookie = cookie(host);
			var response = get("/api/rooms?category=CODING", cookie, 200).path("data");
			assertThat(response.path("totalCount").asInt()).isEqualTo(1);
			var room = response.path("rooms").get(0);
			assertThat(room.path("id").asText()).isEqualTo(roomId);
			assertThat(room.path("goalMinutes").asInt()).isEqualTo(180);
			assertThat(room.path("memberCount").asInt()).isEqualTo(1);
			assertThat(room.path("studyingCount").asInt()).isEqualTo(1);
			assertThat(room.path("member").asBoolean()).isTrue();
			assertThat(room.path("passwordProtected").asBoolean()).isTrue();
			assertThat(room.has("passwordHash")).isFalse();
			assertThat(get("/api/rooms?category=LANGUAGE", cookie, 200).path("data").path("totalCount").asInt()).isZero();
		} finally {
			jdbcTemplate.update("DELETE FROM room_participations WHERE room_id = ?", roomId);
			jdbcTemplate.update("DELETE FROM room_members WHERE room_id = ?", roomId);
			jdbcTemplate.update("DELETE FROM study_rooms WHERE id = ?", roomId);
		}
	}
}
