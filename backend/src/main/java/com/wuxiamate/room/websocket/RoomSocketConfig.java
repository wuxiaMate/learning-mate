package com.wuxiamate.room.websocket;

import java.util.Map;
import java.util.UUID;

import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.server.HandshakeInterceptor;

import com.wuxiamate.global.constant.SessionConst;

import lombok.RequiredArgsConstructor;

/** 수련방 소켓 경로 등록과 입장 권한 검증 */
@Configuration
@EnableWebSocket
@RequiredArgsConstructor
public class RoomSocketConfig implements WebSocketConfigurer {
	private final RoomSignalHandler signals;

	// ------------------------------------------------------------
	// 1. 소켓 등록과 권한 확인
	// ------------------------------------------------------------

	/** 1. 수련방 소켓 경로에 신호 처리기와 사전 권한 검사기 등록 */
	@Override
	public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
		registry.addHandler(signals, "/api/room-socket").addInterceptors(new RoomHandshake());
	}

	/** HTTP 세션과 실제 방 참여를 대조하는 연결 전 검증 */
	private class RoomHandshake implements HandshakeInterceptor {
		/**
		 * 1. 로그인 세션이 없으면 401, 방·참여 식별자 형식 오류 시 400
		 * 2. 현재 입장 자격이 없으면 403, 성공 시 검증한 연결 식별자 보관
		 */
		@Override
		public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
				WebSocketHandler handler, Map<String, Object> attributes) {
			var http = ((ServletServerHttpRequest) request).getServletRequest();
			var session = http.getSession(false);
			if (session == null || !(session.getAttribute(SessionConst.LOGIN_USER_ID) instanceof UUID userId)) {
				response.setStatusCode(HttpStatus.UNAUTHORIZED);
				return false;
			}
			UUID roomId;
			UUID participationId;
			try {
				roomId = parseId(http.getParameter("roomId"));
				participationId = parseId(http.getParameter("participationId"));
			} catch (IllegalArgumentException exception) {
				response.setStatusCode(HttpStatus.BAD_REQUEST);
				return false;
			}
			var identity = new RoomSignalHandler.Identity(roomId, participationId, userId, session.getId());
			if (signals.seat(identity).isEmpty()) {
				response.setStatusCode(HttpStatus.FORBIDDEN);
				return false;
			}
			attributes.put(RoomSignalHandler.IDENTITY, identity);
			return true;
		}

		/** 1. 사전 검증으로 처리를 완료해 추가 후처리 생략 */
		@Override
		public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
				WebSocketHandler handler, Exception exception) {
		}

		/** 1. 누락 또는 36자 형식 불일치 시 IllegalArgumentException, 정상 값은 UUID 변환 */
		private UUID parseId(String value) {
			if (value == null || value.length() != 36) throw new IllegalArgumentException("Invalid room socket identifier");
			return UUID.fromString(value);
		}
	}
}
