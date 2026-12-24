package com.wuxiamate.presence;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.session.Session;
import org.springframework.session.SessionRepository;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.PingMessage;
import org.springframework.web.socket.PongMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import com.wuxiamate.global.constant.SessionConst;
import com.wuxiamate.global.time.AppTime;

import lombok.RequiredArgsConstructor;

/** 앱을 켜 둔 동안 유지하는 접속 확인용 소켓 (주고받는 내용 없이 연결 여부만 사용) */
@Component
@RequiredArgsConstructor
public class AppSocketHandler extends TextWebSocketHandler {
	static final String IDENTITY = "appSocketIdentity";
	private static final long STALE_SECONDS = 45;

	private final AppPresence presence;
	private final AppTime appTime;
	private final SessionRepository<? extends Session> sessions;
	private final ApplicationEventPublisher events;
	private final Map<String, Client> clients = new ConcurrentHashMap<>();

	/** 1. 소켓 등록 후 새로 접속한 회원이면 변경 이벤트 발행 */
	@Override
	public void afterConnectionEstablished(WebSocketSession session) {
		var identity = (Identity) session.getAttributes().get(IDENTITY);
		clients.put(session.getId(), new Client(identity,
				new ConcurrentWebSocketSessionDecorator(session, 3000, 1024), appTime.now()));
		if (presence.connect(identity.userId(), session.getId())) {
			events.publishEvent(new AppPresenceChanged(identity.userId()));
		}
	}

	/** 1. 응답한 소켓의 마지막 확인 시각 갱신 */
	@Override
	protected void handlePongMessage(WebSocketSession session, PongMessage message) {
		clients.computeIfPresent(session.getId(),
				(id, client) -> new Client(client.identity(), client.socket(), appTime.now()));
	}

	/** 1. 닫힌 소켓 정리, 미접속 전환은 유예가 끝난 뒤 처리 */
	@Override
	public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
		remove(session.getId());
	}

	/**
	 * 1. 로그인이 끝났거나 응답이 없는 소켓 종료, 나머지는 응답 확인 요청
	 * 2. 유예가 끝난 회원의 변경 이벤트 발행
	 */
	@Scheduled(fixedDelay = 15_000)
	public void checkSockets() {
		Instant staleAt = appTime.now().minusSeconds(STALE_SECONDS);
		clients.forEach((id, client) -> {
			if (!client.lastResponse().isAfter(staleAt) || !signedIn(client.identity())) {
				close(id, client);
				return;
			}
			try {
				client.socket().sendMessage(new PingMessage());
			} catch (IOException | RuntimeException exception) {
				close(id, client);
			}
		});
	}

	/** 1. 끊긴 뒤 유예가 끝난 회원의 변경 이벤트 발행 */
	@Scheduled(fixedDelay = 3000)
	public void expireClosed() {
		presence.expireDue().forEach(userId -> events.publishEvent(new AppPresenceChanged(userId)));
	}

	/** 1. 연결할 때의 로그인 세션이 같은 회원으로 유지되는지 확인 */
	private boolean signedIn(Identity identity) {
		var session = sessions.findById(identity.loginSessionId());
		return session != null && identity.userId().equals(session.getAttribute(SessionConst.LOGIN_USER_ID));
	}

	/** 1. 등록을 먼저 해제하고 소켓 종료, 이미 끊긴 소켓의 오류는 무시 */
	private void close(String id, Client client) {
		remove(id);
		try {
			client.socket().close(CloseStatus.POLICY_VIOLATION);
		} catch (IOException | RuntimeException ignored) {
			// 이미 끊긴 연결은 추가로 정리할 것이 없다.
		}
	}

	/** 1. 등록된 소켓일 때만 접속 상태에서 제거 */
	private void remove(String id) {
		var client = clients.remove(id);
		if (client != null) presence.disconnect(client.identity().userId(), id);
	}

	/** 연결한 회원과 로그인 세션 */
	record Identity(UUID userId, String loginSessionId) {
	}

	/** 열린 소켓과 마지막 응답 시각 */
	private record Client(Identity identity, ConcurrentWebSocketSessionDecorator socket, Instant lastResponse) {
	}
}
