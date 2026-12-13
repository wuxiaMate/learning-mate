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

## 선언부 주석 보완

선언 앞에서 역할과 처리 순서를 확인할 수 있도록 정리했다. 실행 로직은 유지했다.

```java
// 추가 · 선언부에서 처리 순서와 적용 조건 안내
/** 실시간 좌석 갱신과 영상 연결 신호 중계 */
@Component
@RequiredArgsConstructor
public class RoomSignalHandler extends TextWebSocketHandler {
	static final String IDENTITY = "roomSocketIdentity";
	private static final String PEER = "roomSocketPeer";
	private static final int MESSAGE_LIMIT = 65536;

	private final RoomDao roomDao;
	private final RoomPresence presence;
	private final AppTime appTime;
	private final SessionRepository<? extends Session> sessions;
	private final JsonMapper json = JsonMapper.builder().build();
	private final ConcurrentMap<UUID, Peer> peers = new ConcurrentHashMap<>();

	// ------------------------------------------------------------
	// 1. 연결 자격 확인과 등록
	// ------------------------------------------------------------

	/**
	 * 1. 로그인 세션의 회원과 연결 식별자를 대조해 불일치하면 빈 결과 반환
	 * 2. 현재 입장 상태와 영상 허용 정보 조회
	 */
	Optional<RoomDao.SocketSeat> seat(Identity identity) {
// … 기존 구현 생략
```
