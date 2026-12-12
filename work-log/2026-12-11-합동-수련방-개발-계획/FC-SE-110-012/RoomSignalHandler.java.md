# RoomSignalHandler.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomSignalHandler.java)

커밋된 탈퇴 이벤트를 받아 영상 소켓을 닫고 영향받은 방의 화면 갱신을 알린다.

```java
public class RoomSignalHandler extends TextWebSocketHandler {
    @TransactionalEventListener
    void userWithdrew(RoomAdministration.MembershipsWithdrawn withdrawal) {
        presence.forgetUser(withdrawal.userId());
        for (var peer : peers.values()) {
            if (peer.identity.userId().equals(withdrawal.userId())) terminate(peer, CloseStatus.POLICY_VIOLATION);
        }
        withdrawal.roomIds().forEach(this::broadcast);
    }
}
```
