# RoomSignalHandler.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomSignalHandler.java)

같은 방의 송출자와 시청자 권한을 따로 확인한다. 수신자는 수신 전용 응답과 연결 후보만 보낸다. 수련 상태 변경은 커밋 뒤에 알린다.

## 주요 구현

```java
package com.wuxiamate.room;
// 기존 구현 생략
import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
// 기존 구현 생략
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.session.Session;
import org.springframework.session.SessionRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.PingMessage;
import org.springframework.web.socket.PongMessage;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.TextWebSocketHandler;

// 수정
import com.wuxiamate.focus.service.FocusStateChanged;
import com.wuxiamate.global.constant.SessionConst;
import com.wuxiamate.global.time.AppTime;

import lombok.RequiredArgsConstructor;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
// 기존 구현 생략
@Component
@RequiredArgsConstructor
public class RoomSignalHandler extends TextWebSocketHandler {
// 기존 구현 생략
	private void camera(Peer source, boolean allowed, boolean enabled) {
		boolean sharing = enabled && allowed;
		synchronized (source) {
// 기존 구현 생략
		if (enabled && !allowed) error(source, "CAMERA_REQUIRED");
		broadcast(source.identity.roomId());
	}

// 수정
	/**
	 * 1. 같은 방의 유효한 참여자끼리만 단방향 영상 협상 허용
	 * 2. 송출자의 동의를 확인하고 수신자는 수신 전용 응답과 연결 후보만 반환
	 */
	private void relay(Peer source, boolean allowed, JsonNode message) {
// 수정
		boolean receiving = message.path("receiving").asBoolean(false);
		if (!receiving && (!source.camera || !allowed)) {
			error(source, "CAMERA_REQUIRED");
			return;
		}
		var target = peers.get(UUID.fromString(message.path("to").asText()));
// 수정
		if (target == null || target == source || !target.identity.roomId().equals(source.identity.roomId())) return;
		var destination = seat(target.identity);
		if (destination.isEmpty() || receiving && (!target.camera || !destination.get().cameraAllowed())) return;
		var payload = message.path("payload");
// 수정
		var description = payload.path("description");
		if (!payload.isObject() || payload.size() != 1 || !(description.isObject() || payload.path("candidate").isObject())
				|| description.isObject() && (!(receiving ? "answer" : "offer").equals(description.path("type").asText())
					|| receiving && !description.path("sdp").asText().contains("a=recvonly"))) {
			error(source, "INVALID_MESSAGE");
			return;
		}
// 수정
		send(target, Map.of("type", "signal", "from", source.memberId, "receiving", receiving, "payload", payload));
	}

	@Override
	protected void handlePongMessage(WebSocketSession session, PongMessage message) {
// 기존 구현 생략
	void userWithdrew(RoomAdministration.MembershipsWithdrawn withdrawal) {
		presence.forgetUser(withdrawal.userId());
		for (var peer : peers.values()) {
// 기존 구현 생략
		}
		withdrawal.roomIds().forEach(this::broadcast);
	}

// 수정
	/** 1. 수련 트랜잭션 커밋 후 같은 방에 연결된 멤버에게만 갱신 요청 */
	@TransactionalEventListener
	void focusChanged(FocusStateChanged change) {
		peers.values().stream().filter(peer -> peer.identity.userId().equals(change.userId()))
				.map(peer -> peer.identity.roomId()).distinct().forEach(room ->
						peers.values().stream().filter(peer -> room.equals(peer.identity.roomId()))
								.forEach(peer -> send(peer, Map.of("type", "focus"))));
	}

	void notifyChanged(UUID roomId) {
		broadcast(roomId);
	}

	private void broadcast(UUID roomId) {
		var clients = peers.values().stream().filter(peer -> roomId.equals(peer.identity.roomId())).toList();
		var members = clients.stream().filter(peer -> peer.camera).map(peer -> peer.memberId).toList();
// 수정
		var message = Map.of("type", "peers", "members", members,
				"audience", clients.stream().map(peer -> peer.memberId).toList(), "disconnecting", presence.disconnecting(roomId));
		for (var client : clients) send(client, message);
	}

	private void error(Peer client, String code) {
// 기존 구현 생략
}
```
