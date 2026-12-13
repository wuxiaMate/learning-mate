# RoomSocketConfig.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/websocket/RoomSocketConfig.java) · [전체 변경 기록](../README.md)

수련방 웹소켓 경로와 로그인·참여 검증을 등록한다. 핸들러와 한 패키지에 두어 연결 식별자를 내부에서만 사용한다.

이전 위치는 `backend/src/main/java/com/wuxiamate/room/RoomSocketConfig.java`이다.

```java
// 수정 — 패키지와 참조 경로 반영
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
	// ... 기존 구현 생략
	private final RoomSignalHandler signals;
	// ... 기존 구현 생략
	public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
		registry.addHandler(signals, "/api/room-socket").addInterceptors(new RoomHandshake());
	}
	// ... 기존 구현 생략
}
```
