# RoomSignalHandler.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomSignalHandler.java)

실제 영상 공유 상태가 바뀔 때 켬·끔 활동을 기록한다.

```java
public class RoomSignalHandler extends TextWebSocketHandler {
  private void camera(Peer source, boolean allowed, boolean enabled) {
    boolean sharing = enabled && allowed;
    synchronized (source) {
      if (source.camera != sharing) {
        roomDao.insertActivity(UUID.randomUUID(), source.identity.roomId(), source.identity.userId(),
            sharing ? "SHARE_ON" : "SHARE_OFF", appTime.now()); // 추가
        source.camera = sharing;
      }
    }
    // ... 권한 오류와 알림 생략
  }
}
```
