# RoomSignalHandler.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomSignalHandler.java)

카메라 동의가 철회되면 기존 영상 피어가 목록에서 즉시 빠지도록 알린다.

```java
public class RoomSignalHandler extends TextWebSocketHandler {
  void notifySeatChanged(UUID roomId, UUID memberId, boolean canShare) {
    var peer = peers.get(memberId);
    if (peer != null && peer.camera && !canShare) {
      camera(peer, false, false);
    } else {
      broadcast(roomId);
    }
  }
}
```
