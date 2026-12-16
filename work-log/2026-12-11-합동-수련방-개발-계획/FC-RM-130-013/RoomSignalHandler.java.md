# RoomSignalHandler.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomSignalHandler.java)

HTTP 쓰기 작업이 같은 방의 상세 화면을 갱신할 수 있게 알림 진입점을 제공한다.

```java
public class RoomSignalHandler extends TextWebSocketHandler {
  // ... WebSocket 처리 생략
  void notifyChanged(UUID roomId) {
    broadcast(roomId);
  }
}
```
