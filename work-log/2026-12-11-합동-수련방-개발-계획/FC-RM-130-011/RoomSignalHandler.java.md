# RoomSignalHandler.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomSignalHandler.java)

인증된 소켓의 마지막 응답을 확인하고 연결이 끊긴 멤버의 상태를 같은 방에 알린다.

```java
public class RoomSignalHandler extends TextWebSocketHandler {
  // ... 기존 시그널링 생략
  @Override
  public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
    var client = (Peer) session.getAttributes().get(PEER);
    if (client != null) {
      presence.detach(client.identity.participationId(), client.socket.getId()); // 추가
      if (peers.remove(client.memberId, client)) broadcast(client.identity.roomId());
    }
  }
}
```
