# RoomSignalHandler.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/websocket/RoomSignalHandler.java) · [전체 변경 기록](../README.md)

접속을 검사하고 영상 신호와 방 상태를 전달한다. 컨트롤러와 스케줄러가 쓰는 알림 메서드 및 테스트에서 호출하는 연결 검사를 공개했다.

이전 위치는 `backend/src/main/java/com/wuxiamate/room/RoomSignalHandler.java`이다.

```java
// 수정 — 패키지와 참조 경로 반영
package com.wuxiamate.room.websocket;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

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

import com.wuxiamate.focus.service.FocusStateChanged;
import com.wuxiamate.global.constant.SessionConst;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.room.dao.RoomDao;
import com.wuxiamate.room.event.MembershipsWithdrawn;

import lombok.RequiredArgsConstructor;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
@RequiredArgsConstructor
public class RoomSignalHandler extends TextWebSocketHandler {
	// ... 기존 구현 생략
	private final RoomDao roomDao;
	private final RoomPresence presence;
	// ... 기존 구현 생략
	public void notifySeatChanged(UUID roomId, UUID memberId, boolean canShare) {
		var peer = peers.get(memberId);
		if (peer != null && peer.camera && !canShare) {
			camera(peer, false, false);
		} else {
			broadcast(roomId);
		}
	}
	// ... 기존 구현 생략
	public void notifyChanged(UUID roomId) {
		broadcast(roomId);
	}
	// ... 기존 구현 생략
	public void checkActiveSockets() {
		Instant staleAt = appTime.now().minusSeconds(45);
		for (var peer : peers.values()) {
			var current = seat(peer.identity);
			if (current.isEmpty() || !peer.lastResponse.isAfter(staleAt)) {
				terminate(peer, CloseStatus.POLICY_VIOLATION);
			} else {
				if (peer.camera && !current.get().cameraAllowed()) camera(peer, false, false);
				try {
					peer.socket.sendMessage(new PingMessage());
				} catch (IOException | RuntimeException exception) {
					terminate(peer, CloseStatus.SERVER_ERROR);
				}
			}
		}
		presence.expireDue().forEach(this::broadcast);
	}
	// ... 기존 구현 생략
}
```
