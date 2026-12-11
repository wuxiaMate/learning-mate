# RoomPresence.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomPresence.java)

소켓 ID별로 연결과 유예를 관리하고 120초 뒤 해당 입장만 종료한다. 서버가 다시 시작하면 기존 입장에는 복구 유예를 부여한다.

```java
@Component
public class RoomPresence {
  // ... 상태와 주입 생략
  synchronized void detach(UUID participationId, String socketId) {
    var current = connections.get(participationId);
    if (current == null || !current.socketId().equals(socketId) || current.deadline() != null) return;
    connections.put(participationId,
        new Connection(current.entry(), current.memberId(), socketId, now().plusSeconds(GRACE_SECONDS)));
  }
  // ... 만료와 재연결 처리 생략
}
```
