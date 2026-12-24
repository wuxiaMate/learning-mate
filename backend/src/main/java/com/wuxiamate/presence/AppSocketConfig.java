package com.wuxiamate.presence;

import java.util.Map;
import java.util.UUID;

import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.server.HandshakeInterceptor;

import com.wuxiamate.global.constant.SessionConst;

import lombok.RequiredArgsConstructor;

/** 앱 접속 소켓 경로 등록과 로그인 확인 (@EnableWebSocket은 RoomSocketConfig에 선언) */
@Configuration
@RequiredArgsConstructor
public class AppSocketConfig implements WebSocketConfigurer {
	private final AppSocketHandler sockets;

	/** 1. 앱 접속 소켓 경로에 처리기와 로그인 검사기 등록 */
	@Override
	public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
		registry.addHandler(sockets, "/api/app-socket").addInterceptors(new LoginHandshake());
	}

	/** 로그인한 회원만 연결을 허용하는 사전 검사 */
	private static class LoginHandshake implements HandshakeInterceptor {
		/** 1. 로그인 세션이 없으면 401, 있으면 회원과 세션 식별자 보관 */
		@Override
		public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
				WebSocketHandler handler, Map<String, Object> attributes) {
			var session = ((ServletServerHttpRequest) request).getServletRequest().getSession(false);
			if (session == null || !(session.getAttribute(SessionConst.LOGIN_USER_ID) instanceof UUID userId)) {
				response.setStatusCode(HttpStatus.UNAUTHORIZED);
				return false;
			}
			attributes.put(AppSocketHandler.IDENTITY, new AppSocketHandler.Identity(userId, session.getId()));
			return true;
		}

		/** 1. 사전 검증으로 처리를 완료해 추가 후처리 생략 */
		@Override
		public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
				WebSocketHandler handler, Exception exception) {
		}
	}
}
