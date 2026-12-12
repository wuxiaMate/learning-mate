# RoomSocketConfig.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomSocketConfig.java)

전용 WebSocket 경로에서 세션 쿠키, 방과 입장을 대조해 연결을 승인한다. Spring의 동일 출처 검사를 재사용한다.

```java
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
@RequiredArgsConstructor
public class RoomSocketConfig implements WebSocketConfigurer {
    private final RoomSignalHandler signals;

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(signals, "/api/room-socket").addInterceptors(new RoomHandshake()); // 추가
    }
    // ... 세션 및 현재 입장 검증 생략
}
```
