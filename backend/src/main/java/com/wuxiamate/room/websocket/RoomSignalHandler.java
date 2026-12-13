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
	static final String IDENTITY = "roomSocketIdentity";
	private static final String PEER = "roomSocketPeer";
	private static final int MESSAGE_LIMIT = 65536;

	private final RoomDao roomDao;
	private final RoomPresence presence;
	private final AppTime appTime;
	private final SessionRepository<? extends Session> sessions;
	private final JsonMapper json = JsonMapper.builder().build();
	private final ConcurrentMap<UUID, Peer> peers = new ConcurrentHashMap<>();

	Optional<RoomDao.SocketSeat> seat(Identity identity) {
		var session = sessions.findById(identity.loginSessionId());
		if (session == null || !identity.userId().equals(session.getAttribute(SessionConst.LOGIN_USER_ID))) {
			return Optional.empty();
		}
		return roomDao.findSocketSeat(identity.roomId(), identity.userId(), identity.participationId());
	}

	@Override
	public void afterConnectionEstablished(WebSocketSession session) throws IOException {
		var identity = (Identity) session.getAttributes().get(IDENTITY);
		var seat = seat(identity);
		if (seat.isEmpty() || !presence.attach(identity, seat.get().memberId(), session.getId())) {
			session.close(CloseStatus.POLICY_VIOLATION);
			return;
		}
		session.setTextMessageSizeLimit(MESSAGE_LIMIT);
		var client = new Peer(identity, seat.get().memberId(),
				new ConcurrentWebSocketSessionDecorator(session, 3000, 2 * MESSAGE_LIMIT), appTime.now());
		session.getAttributes().put(PEER, client);
		var previous = peers.put(client.memberId, client);
		if (previous != null) terminate(previous, CloseStatus.NORMAL.withReason("replaced"));
		send(client, Map.of("type", "hello", "memberId", client.memberId));
		broadcast(client.identity.roomId());
	}

	@Override
	protected void handleTextMessage(WebSocketSession session, TextMessage text) {
		var source = (Peer) session.getAttributes().get(PEER);
		if (source == null || peers.get(source.memberId) != source) return;
		source.lastResponse = appTime.now();
		var current = seat(source.identity);
		if (current.isEmpty()) {
			terminate(source, CloseStatus.POLICY_VIOLATION);
			return;
		}
		try {
			var message = json.readTree(text.getPayload());
			switch (message.path("type").asText()) {
				case "camera" -> camera(source, current.get().cameraAllowed(), message.path("enabled").asBoolean());
				case "signal" -> relay(source, current.get().cameraAllowed(), message);
				default -> error(source, "INVALID_MESSAGE");
			}
		} catch (IllegalArgumentException | JacksonException exception) {
			error(source, "INVALID_MESSAGE");
		}
	}

	private void camera(Peer source, boolean allowed, boolean enabled) {
		boolean sharing = enabled && allowed;
		synchronized (source) {
			if (source.camera != sharing) {
				roomDao.insertActivity(UUID.randomUUID(), source.identity.roomId(), source.identity.userId(),
						sharing ? "SHARE_ON" : "SHARE_OFF", appTime.now());
				source.camera = sharing;
			}
		}
		if (enabled && !allowed) error(source, "CAMERA_REQUIRED");
		broadcast(source.identity.roomId());
	}

	/**
	 * 1. 같은 방의 유효한 참여자끼리만 단방향 영상 협상 허용
	 * 2. 송출자의 동의를 확인하고 수신자는 수신 전용 응답과 연결 후보만 반환
	 */
	private void relay(Peer source, boolean allowed, JsonNode message) {
		boolean receiving = message.path("receiving").asBoolean(false);
		if (!receiving && (!source.camera || !allowed)) {
			error(source, "CAMERA_REQUIRED");
			return;
		}
		var target = peers.get(UUID.fromString(message.path("to").asText()));
		if (target == null || target == source || !target.identity.roomId().equals(source.identity.roomId())) return;
		var destination = seat(target.identity);
		if (destination.isEmpty() || receiving && (!target.camera || !destination.get().cameraAllowed())) return;
		var payload = message.path("payload");
		var description = payload.path("description");
		if (!payload.isObject() || payload.size() != 1 || !(description.isObject() || payload.path("candidate").isObject())
				|| description.isObject() && (!(receiving ? "answer" : "offer").equals(description.path("type").asText())
					|| receiving && !description.path("sdp").asText().contains("a=recvonly"))) {
			error(source, "INVALID_MESSAGE");
			return;
		}
		send(target, Map.of("type", "signal", "from", source.memberId, "receiving", receiving, "payload", payload));
	}

	@Override
	protected void handlePongMessage(WebSocketSession session, PongMessage message) {
		var client = (Peer) session.getAttributes().get(PEER);
		if (client != null) client.lastResponse = appTime.now();
	}

	@Scheduled(fixedDelay = 5000)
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

	@Override
	public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
		var client = (Peer) session.getAttributes().get(PEER);
		if (client != null) {
			presence.detach(client.identity.participationId(), client.socket.getId());
			if (peers.remove(client.memberId, client)) broadcast(client.identity.roomId());
		}
	}

	@Override
	public void handleTransportError(WebSocketSession session, Throwable exception) {
		var client = (Peer) session.getAttributes().get(PEER);
		if (client != null) terminate(client, CloseStatus.SERVER_ERROR);
	}

	public void notifySeatChanged(UUID roomId, UUID memberId, boolean canShare) {
		var peer = peers.get(memberId);
		if (peer != null && peer.camera && !canShare) {
			camera(peer, false, false);
		} else {
			broadcast(roomId);
		}
	}

	@TransactionalEventListener
	void userWithdrew(MembershipsWithdrawn withdrawal) {
		presence.forgetUser(withdrawal.userId());
		for (var peer : peers.values()) {
			if (peer.identity.userId().equals(withdrawal.userId())) terminate(peer, CloseStatus.POLICY_VIOLATION);
		}
		withdrawal.roomIds().forEach(this::broadcast);
	}

	/** 1. 수련 트랜잭션 커밋 후 같은 방에 연결된 멤버에게만 갱신 요청 */
	@TransactionalEventListener
	void focusChanged(FocusStateChanged change) {
		peers.values().stream().filter(peer -> peer.identity.userId().equals(change.userId()))
				.map(peer -> peer.identity.roomId()).distinct().forEach(room ->
						peers.values().stream().filter(peer -> room.equals(peer.identity.roomId()))
								.forEach(peer -> send(peer, Map.of("type", "focus"))));
	}

	public void notifyChanged(UUID roomId) {
		broadcast(roomId);
	}

	private void broadcast(UUID roomId) {
		var clients = peers.values().stream().filter(peer -> roomId.equals(peer.identity.roomId())).toList();
		var members = clients.stream().filter(peer -> peer.camera).map(peer -> peer.memberId).toList();
		var message = Map.of("type", "peers", "members", members,
				"audience", clients.stream().map(peer -> peer.memberId).toList(), "disconnecting", presence.disconnecting(roomId));
		for (var client : clients) send(client, message);
	}

	private void error(Peer client, String code) {
		send(client, Map.of("type", "error", "code", code));
	}

	private void send(Peer client, Object message) {
		if (!client.socket.isOpen()) return;
		try {
			client.socket.sendMessage(new TextMessage(json.writeValueAsString(message)));
		} catch (IOException | RuntimeException exception) {
			terminate(client, CloseStatus.SERVER_ERROR);
		}
	}

	private void terminate(Peer client, CloseStatus status) {
		presence.detach(client.identity.participationId(), client.socket.getId());
		boolean removed = peers.remove(client.memberId, client);
		try {
			client.socket.close(status);
		} catch (IOException ignored) {
			// The transport is already unusable.
		}
		if (removed) broadcast(client.identity.roomId());
	}

	record Identity(UUID roomId, UUID participationId, UUID userId, String loginSessionId) {
	}

	private static final class Peer {
		private final Identity identity;
		private final UUID memberId;
		private final ConcurrentWebSocketSessionDecorator socket;
		private volatile boolean camera;
		private volatile Instant lastResponse;

		private Peer(Identity identity, UUID memberId, ConcurrentWebSocketSessionDecorator socket, Instant lastResponse) {
			this.identity = identity;
			this.memberId = memberId;
			this.socket = socket;
			this.lastResponse = lastResponse;
		}
	}
}
