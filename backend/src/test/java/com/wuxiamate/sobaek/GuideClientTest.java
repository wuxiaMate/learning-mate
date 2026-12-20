package com.wuxiamate.sobaek;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;
import com.wuxiamate.room.dao.RoomDao;
import com.wuxiamate.room.dao.RoomDao.RoomRow;
import com.wuxiamate.room.dto.response.RoomEntry;

class GuideClientTest {

	@Test
	void sendsOnlyConfirmedRoomScopeAndReturnsTypedNavigation() throws Exception {
		// 다른 사람이 방장인 방의 실제 멤버이며 요청에는 사용자·권한 필드가 없다.
		var userId = UUID.randomUUID();
		var roomId = UUID.randomUUID();
		var rooms = mock(RoomDao.class);
		when(rooms.findMember(roomId, userId)).thenReturn(Optional.of(mock(RoomEntry.Member.class)));
		when(rooms.findRoom(roomId)).thenReturn(Optional.of(
				new RoomRow(roomId, UUID.randomUUID(), 4, null, null, "OPEN", 1)));
		var body = new AtomicReference<String>();
		var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/guide", exchange -> {
			try (exchange) {
				body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
				var data = "{\"type\":\"guide\",\"text\":\"공지 확인\",\"destination\":\"together-room\"}"
						.getBytes(StandardCharsets.UTF_8);
				exchange.getResponseHeaders().set("Content-Type", "application/json");
				exchange.sendResponseHeaders(200, data.length);
				exchange.getResponseBody().write(data);
			}
		});
		server.start();
		try {
			var client = new GuideClient(rooms, "http://127.0.0.1:" + server.getAddress().getPort(), "t".repeat(32));
			var reply = client.ask(userId, new GuideController.Prompt("방 공지 어디야", null, null, null, roomId));
			assertEquals(new GuideClient.Destination("together-room", null, false, roomId), reply.navigation());
			assertTrue(body.get().contains("\"room\":true"));
			assertTrue(body.get().contains("\"owner\":false"));
			assertFalse(body.get().contains(roomId.toString()));
			assertFalse(body.get().contains(userId.toString()));

			var wrongRoom = client.ask(userId, new GuideController.Prompt("방 공지 어디야", null, null, null, UUID.randomUUID()));
			assertNull(wrongRoom.navigation());
			assertFalse(body.get().contains("\"owner\""));
		} finally {
			server.stop(0);
		}
	}

	@Test
	void rejectsUnregisteredPanelAndParsesKnownTab() {
		// 모델 문자열·외부 주소를 통과시키지 않고 등록된 탭만 구조화한다.
		assertNull(GuideClient.destination("end", null));
		assertNull(GuideClient.destination("https://example.test", null));
		assertNull(GuideClient.destination("taxonomy, tab=admin", null));
		assertEquals(new GuideClient.Destination("taxonomy", "exams", false, null),
				GuideClient.destination("taxonomy, tab=exams", null));
	}
}
