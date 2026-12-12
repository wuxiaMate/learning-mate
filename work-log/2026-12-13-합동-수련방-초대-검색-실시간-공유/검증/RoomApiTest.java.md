# RoomApiTest.java

[원본 파일](../../../backend/src/test/java/com/wuxiamate/room/RoomApiTest.java)

검색과 카테고리 조합, 초대 권한·만료·재발급, 진행 중인 수련의 자정 계산, 고정 공지와 최신 공지, 영물 자리의 영상 협상 응답을 검증한다.

## 주요 구현

```java
package com.wuxiamate.room;
// 기존 구현 생략
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
// 기존 구현 생략
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.net.http.WebSocketHandshakeException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
// 기존 구현 생략
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
// 기존 구현 생략
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
// 기존 구현 생략
import com.wuxiamate.support.FocusDataApiTestSupport;
import com.wuxiamate.user.service.AccountPurgeService;
// 기존 구현 생략
class RoomApiTest extends FocusDataApiTestSupport {
// 기존 구현 생략
	@Autowired
	private RoomInactiveHostJob roomInactiveHostJob;
	@Autowired
	private AccountPurgeService accountPurgeService;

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

	@Test
	void createsRoomWithPinnedNoticeAndSafelyRetries() throws Exception {
		var host = user();
// 기존 구현 생략
	void snapshotRequiresPresenceAndClipsFocusAtKoreanMidnight() throws Exception {
		var host = user();
		var other = user();
// 기존 구현 생략
			var start = Instant.parse("2026-12-10T14:00:00Z");
			var end = Instant.parse("2026-12-10T17:00:00Z");
			UUID finished = session(host, 1, "ENDED", start, end);
			segment(finished, 1, "FOCUS", start, end);
// 수정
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
// 수정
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
// 기존 구현 생략
	void websocketRelaysOnlyBetweenConsentingRoomPeers() throws Exception {
		String hostCookie = cookie(user());
		String guestCookie = cookie(user());
// 기존 구현 생략
			guestSocket = connectSocket(guestCookie, roomId, guestEntryId, guest);
			petSocket = connectSocket(petCookie, roomId, petEntry.path("participationId").asText(), pet);
			String hostMember = host.next("hello").path("memberId").asText();
			String guestMember = guest.next("hello").path("memberId").asText();
// 수정
			String petMember = pet.next("hello").path("memberId").asText();
			hostSocket.sendText("{\"type\":\"camera\",\"enabled\":true}", true).join();
			guestSocket.sendText("{\"type\":\"camera\",\"enabled\":true}", true).join();
			while (host.next("peers").path("members").size() != 2) {
				// Wait until both camera sockets have announced their readiness.
// 기존 구현 생략
					{"type":"signal","to":"%s","payload":{"description":{"type":"offer","sdp":"test-offer"}}}
					""".formatted(guestMember);
			petSocket.sendText(message, true).join();
			org.assertj.core.api.Assertions.assertThat(pet.next("error").path("code").asText()).isEqualTo("CAMERA_REQUIRED");
// 수정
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
// 기존 구현 생략
}
```
