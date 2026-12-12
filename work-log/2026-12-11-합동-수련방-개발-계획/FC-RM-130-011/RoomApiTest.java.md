# RoomApiTest.java

[원본 파일](../../../backend/src/test/java/com/wuxiamate/room/RoomApiTest.java)

실제 WebSocket에서 다른 멤버의 끊김 표시와 119초 복구, 120초 만료, 방장 유지, 같은 멤버의 새 입장을 확인한다.

```java
class RoomApiTest extends FocusDataApiTestSupport {
  @Test
  void roomSocketReconnectRetainsMembershipAndExpiresOnlyTheEntry() throws Exception {
    // ... 방 생성과 두 소켓 연결 생략
    testClock.set(now.plusSeconds(239));
    roomSignals.checkActiveSockets();
    assertThat(jdbcTemplate.queryForObject("SELECT leave_reason FROM room_participations WHERE id = ?",
        String.class, participation)).isEqualTo("DISCONNECTED");
    // ... 같은 멤버·방장 확인 생략
  }
}
```
