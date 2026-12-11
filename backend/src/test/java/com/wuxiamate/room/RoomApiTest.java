package com.wuxiamate.room;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import com.wuxiamate.support.FocusDataApiTestSupport;

class RoomApiTest extends FocusDataApiTestSupport {
	@LocalServerPort
	private int port;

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

	private JsonNode postRoom(String cookie, String body, int expectedStatus) throws Exception {
		var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/rooms"))
				.header("Content-Type", "application/json")
				.header("Cookie", cookie)
				.POST(HttpRequest.BodyPublishers.ofString(body)).build();
		var response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
		assertThat(response.statusCode()).as(response.body()).isEqualTo(expectedStatus);
		return JsonMapper.builder().build().readTree(response.body());
	}

	@Test
	void listRequiresLoginAndFiltersCategories() throws Exception {
		get("/api/rooms", null, 401);
		String cookie = cookie(user());

		var response = get("/api/rooms?category=CODING", cookie, 200);
		assertThat(response.path("data").path("rooms").isArray()).isTrue();
		assertThat(response.path("data").path("totalCount").asInt(-1)).isZero();
		get("/api/rooms?category=WRONG", cookie, 400);
	}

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
