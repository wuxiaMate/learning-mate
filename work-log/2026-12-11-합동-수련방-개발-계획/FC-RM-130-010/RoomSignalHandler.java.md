# RoomSignalHandler.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomSignalHandler.java)

현재 입장의 카메라 동의를 검증하고 같은 방의 준비된 두 소켓 사이에 SDP와 ICE만 전달한다. 브라우저 영상은 피어 간 연결을 사용한다.

```java
import org.springframework.web.socket.handler.TextWebSocketHandler;

@Component
@RequiredArgsConstructor
public class RoomSignalHandler extends TextWebSocketHandler {
    // ... 소켓과 메시지 검증 생략
    private void relay(Peer source, boolean allowed, JsonNode message) {
        if (!source.camera || !allowed) {
            error(source, "CAMERA_REQUIRED");
            return;
        }
        // ... 대상의 방과 현재 동의 유효성, 구조 검증 생략
        send(target, Map.of("type", "signal", "from", source.memberId, "payload", payload)); // 추가
    }
}
```
