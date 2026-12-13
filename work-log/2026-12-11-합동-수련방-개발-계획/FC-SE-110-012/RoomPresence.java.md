# RoomPresence.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomPresence.java)

탈퇴가 확정되면 해당 계정의 재접속 대기 상태를 제거한다.

```java
public class RoomPresence {
    synchronized void forgetUser(UUID userId) {
        connections.values().removeIf(connection -> userId.equals(connection.entry().userId()));
    }
}
```
