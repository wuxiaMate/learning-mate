package com.wuxiamate.room;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.wuxiamate.support.FocusDataApiTestSupport;

class RoomApiTest extends FocusDataApiTestSupport {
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
