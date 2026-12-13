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

@Configuration
@EnableWebSocket
@RequiredArgsConstructor
public class RoomSocketConfig implements WebSocketConfigurer {
	private final RoomSignalHandler signals;

	@Override
	public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
		registry.addHandler(signals, "/api/room-socket").addInterceptors(new RoomHandshake());
	}

	private class RoomHandshake implements HandshakeInterceptor {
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

		@Override
		public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
				WebSocketHandler handler, Exception exception) {
		}

		private UUID parseId(String value) {
			if (value == null || value.length() != 36) throw new IllegalArgumentException("Invalid room socket identifier");
			return UUID.fromString(value);
		}
	}
}
