package com.wuxiamate.room.websocket;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import org.springframework.context.event.EventListener;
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
import com.wuxiamate.presence.AppPresenceChanged;
import com.wuxiamate.room.dao.RoomDao;
import com.wuxiamate.room.event.MembershipsWithdrawn;
import com.wuxiamate.room.service.RoomLiveKit;

import lombok.RequiredArgsConstructor;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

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
	private final RoomLiveKit liveKit;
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
		var session = sessions.findById(identity.loginSessionId());
		if (session == null || !identity.userId().equals(session.getAttribute(SessionConst.LOGIN_USER_ID))) {
			return Optional.empty();
		}
		return roomDao.findSocketSeat(identity.roomId(), identity.userId(), identity.participationId());
	}

	/**
	 * 1. 참여가 없거나 재연결 기한 초과 시 정책 위반으로 종료
	 * 2. 메시지 크기 제한 후 새 연결 등록, 이전 연결 교체
	 * 3. 본인 식별 정보 전송 후 방 갱신 알림
	 */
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
		client.mayPublish = liveKit.enabled() && seat.get().cameraAllowed();
		session.getAttributes().put(PEER, client);
		var previous = peers.put(client.memberId, client);
		if (previous != null) terminate(previous, CloseStatus.NORMAL.withReason("replaced"));
		if (liveKit.enabled()) {
			send(client, Map.of("type", "hello", "memberId", client.memberId, "media",
					liveKit.connection(identity.roomId(), client.mediaIdentity, seat.get().cameraAllowed())));
		} else {
			send(client, Map.of("type", "hello", "memberId", client.memberId));
		}
		broadcast(client.identity.roomId());
	}

	// ------------------------------------------------------------
	// 2. 메시지 수신과 영상 협상
	// ------------------------------------------------------------

	/**
	 * 1. 이전 연결 무시, 입장 자격 소멸 시 종료
	 * 2. 카메라 변경과 연결 신호 분기, 잘못된 형식은 INVALID_MESSAGE 전달
	 */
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
				case "camera" -> {
					boolean enabled = message.path("enabled").asBoolean();
					String track = message.path("trackSid").asText();
					if (liveKit.enabled() && enabled && !track.matches("TR_[a-zA-Z0-9]+")) {
						error(source, "INVALID_MESSAGE");
					} else {
						synchronized (source) {
							boolean newTrack = enabled && !track.equals(source.trackSid);
							source.trackSid = enabled ? track : "";
							camera(source, current.get().cameraAllowed(), enabled);
							if (liveKit.enabled() && current.get().cameraAllowed() && newTrack) {
								// 새 트랙 ID를 기준으로 판정을 받고 그 트랙의 녹화를 요청한다.
								source.lastAnalysis = Instant.MIN;
								liveKit.record(source.identity.roomId(), source.mediaIdentity, track);
							}
						}
					}
				}
				case "signal" -> {
					if (!liveKit.enabled()) relay(source, current.get().cameraAllowed(), message);
				}
				default -> error(source, "INVALID_MESSAGE");
			}
		} catch (IllegalArgumentException | JacksonException exception) {
			error(source, "INVALID_MESSAGE");
		}
	}

	/**
	 * 1. 동의를 확인하고 실제 공유 상태가 바뀐 경우만 활동 저장
	 * 2. 허용되지 않은 공유 요청은 CAMERA_REQUIRED, 같은 방에 갱신 알림
	 */
	private void camera(Peer source, boolean allowed, boolean enabled) {
		boolean sharing = enabled && allowed;
		boolean revoke;
		synchronized (source) {
			revoke = !allowed && source.mayPublish;
			if (revoke) source.mayPublish = false;
			if (source.camera != sharing) {
				roomDao.insertActivity(UUID.randomUUID(), source.identity.roomId(), source.identity.userId(),
						sharing ? "SHARE_ON" : "SHARE_OFF", appTime.now());
				source.camera = sharing;
				if (!sharing) source.lastAnalysis = Instant.MIN;
			}
		}
		if (revoke) liveKit.restrictToViewing(source.identity.roomId(), source.mediaIdentity);
		if (!allowed && (enabled || revoke)) {
			error(source, "CAMERA_REQUIRED");
		}
		broadcast(source.identity.roomId());
	}

	/**
	 * 1. 미동의 송출 요청은 CAMERA_REQUIRED, 다른 방이나 본인 대상은 무시
	 * 2. 영상 협상 데이터 형식과 송수신 방향을 확인하고 대상에게만 중계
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

	// ------------------------------------------------------------
	// 3. 접속 확인과 종료
	// ------------------------------------------------------------

	/** 1. 연결된 소켓의 마지막 응답 시각 갱신 */
	@Override
	protected void handlePongMessage(WebSocketSession session, PongMessage message) {
		var client = (Peer) session.getAttributes().get(PEER);
		if (client != null) client.lastResponse = appTime.now();
	}

	/**
	 * 1. 입장 자격이 사라지거나 45초 이상 응답 없는 연결 종료
	 * 2. 영상 권한 회수 시 공유 중단, 유효한 연결은 응답 확인 요청
	 * 3. 재접속 기한을 넘긴 방에 갱신 알림
	 */
	@Scheduled(fixedDelay = 5000)
	public void checkActiveSockets() {
		Instant staleAt = appTime.now().minusSeconds(45);
		for (var peer : peers.values()) {
			var current = seat(peer.identity);
			if (current.isEmpty() || !peer.lastResponse.isAfter(staleAt)) {
				terminate(peer, CloseStatus.POLICY_VIOLATION);
			} else {
				if ((peer.camera || peer.mayPublish) && !current.get().cameraAllowed()) camera(peer, false, false);
				try {
					peer.socket.sendMessage(new PingMessage());
				} catch (IOException | RuntimeException exception) {
					terminate(peer, CloseStatus.SERVER_ERROR);
				}
			}
		}
		presence.expireDue().forEach(this::broadcast);
	}

	/** 1. 종료 소켓의 재접속 유예 처리 후 현재 연결을 제거한 경우만 갱신 알림 */
	@Override
	public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
		var client = (Peer) session.getAttributes().get(PEER);
		if (client != null) {
			presence.detach(client.identity.participationId(), client.socket.getId());
			if (peers.remove(client.memberId, client)) {
				liveKit.remove(client.identity.roomId(), client.mediaIdentity);
				broadcast(client.identity.roomId());
			}
		}
	}

	/** 1. 연결 정보가 있으면 서버 오류 상태로 종료 */
	@Override
	public void handleTransportError(WebSocketSession session, Throwable exception) {
		var client = (Peer) session.getAttributes().get(PEER);
		if (client != null) terminate(client, CloseStatus.SERVER_ERROR);
	}

	// ------------------------------------------------------------
	// 4. 좌석과 회원 상태 알림
	// ------------------------------------------------------------

	/** 1. 영상 권한이 해제된 좌석의 공유 중지 후 방 갱신 알림 */
	public void notifySeatChanged(UUID roomId, UUID memberId, boolean canShare) {
		var peer = peers.get(memberId);
		if (peer != null && (peer.camera || peer.mayPublish) && !canShare) {
			camera(peer, false, false);
		} else {
			broadcast(roomId);
		}
	}

	/** 1. 탈퇴 회원의 연결을 종료하고 참여 추적 정보 정리 */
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

	/** 1. 회원의 앱 접속 여부가 바뀌면 참여한 방에 현황 갱신 요청 */
	@EventListener
	void appPresenceChanged(AppPresenceChanged change) {
		roomDao.findActiveRoomIds(change.userId()).forEach(this::broadcast);
	}

	/** 1. 변경된 방의 연결에 현황 갱신 요청 */
	public void notifyChanged(UUID roomId) {
		broadcast(roomId);
	}

	public boolean sendAnalysis(UUID roomId, UUID memberId, String mediaIdentity, String trackSid, String presenceState,
			boolean usingPhone, String attention, Instant observedAt) {
		// 방과 카메라 발행 연결이 일치하고 공유 권한이 남아 있는 멤버의 소켓을 찾는다.
		var peer = peers.get(memberId);
		if (!liveKit.enabled() || peer == null || !peer.identity.roomId().equals(roomId)
				|| !peer.mediaIdentity.equals(mediaIdentity) || !seat(peer.identity).map(RoomDao.SocketSeat::cameraAllowed).orElse(false)) {
			return false;
		}
		synchronized (peer) {
			// 카메라를 끄기 전 트랙의 판정이나 순서가 뒤집힌 판정은 버린다.
			if (!peer.camera || !trackSid.equals(peer.trackSid) || !observedAt.isAfter(peer.lastAnalysis)) return false;
			peer.lastAnalysis = observedAt;
			send(peer, Map.of("type", "analysis", "presence", presenceState,
					"usingPhone", usingPhone, "attention", attention, "observedAt", observedAt.toString()));
			return true;
		}
	}

	// ------------------------------------------------------------
	// 5. 메시지 전송과 연결 정리
	// ------------------------------------------------------------

	/** 1. 지정된 방에 연결된 사용자에게만 변경 정보 전송 */
	private void broadcast(UUID roomId) {
		var clients = peers.values().stream().filter(peer -> roomId.equals(peer.identity.roomId())).toList();
		var members = clients.stream().filter(peer -> peer.camera).map(peer -> peer.memberId).toList();
		var message = Map.of("type", "peers", "members", members,
				"audience", clients.stream().map(peer -> peer.memberId).toList(), "disconnecting", presence.disconnecting(roomId));
		for (var client : clients) send(client, message);
	}

	/** 1. 해당 연결에 오류 코드 전송 */
	private void error(Peer client, String code) {
		send(client, Map.of("type", "error", "code", code));
	}

	/** 1. 닫힌 소켓이면 무시, 전송 실패 시 연결 종료 */
	private void send(Peer client, Object message) {
		if (!client.socket.isOpen()) return;
		try {
			client.socket.sendMessage(new TextMessage(json.writeValueAsString(message)));
		} catch (IOException | RuntimeException exception) {
			terminate(client, CloseStatus.SERVER_ERROR);
		}
	}

	/**
	 * 1. 현재 연결 해제 후 소켓 닫기, 이미 전송 불가 상태인 경우 종료 오류 무시
	 * 2. 제거한 연결의 방에 갱신 알림
	 */
	private void terminate(Peer client, CloseStatus status) {
		presence.detach(client.identity.participationId(), client.socket.getId());
		boolean removed = peers.remove(client.memberId, client);
		liveKit.remove(client.identity.roomId(), client.mediaIdentity);
		try {
			client.socket.close(status);
		} catch (IOException ignored) {

		}
		if (removed) broadcast(client.identity.roomId());
	}

	/** 방·입장·회원·로그인 세션을 묶은 연결 식별 정보 */
	record Identity(UUID roomId, UUID participationId, UUID userId, String loginSessionId) {
	}

	/** 접속 회원의 소켓과 최근 응답 시각 */
	private static final class Peer {
		private final Identity identity;
		private final UUID memberId;
		private final String mediaIdentity;
		private final ConcurrentWebSocketSessionDecorator socket;
		private volatile boolean camera;
		private volatile boolean mayPublish;
		private String trackSid = "";
		private Instant lastAnalysis = Instant.MIN;
		private volatile Instant lastResponse;

		/** 1. 식별 정보와 멤버·소켓 및 마지막 응답 시각 보관 */
		private Peer(Identity identity, UUID memberId, ConcurrentWebSocketSessionDecorator socket, Instant lastResponse) {
			this.identity = identity;
			this.memberId = memberId;
			this.mediaIdentity = memberId + ":" + UUID.randomUUID();
			this.socket = socket;
			this.lastResponse = lastResponse;
		}
	}
}
