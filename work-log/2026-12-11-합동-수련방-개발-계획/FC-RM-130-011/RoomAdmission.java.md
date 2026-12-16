# RoomAdmission.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomAdmission.java)

유예가 만료된 사용자가 기존 멤버로 다시 입장하면 새 입장과 재연결 기록을 저장한다.

```java
public class RoomAdmission {
  // ... 기존 검사 생략
  public RoomEntry.Participation join(UUID roomId, UUID userId, RoomJoinRequest request) {
    // ... 기존 입장 조회 생략
    boolean reconnecting = roomDao.findLastLeaveReason(roomId, userId).filter("DISCONNECTED"::equals).isPresent();
    // ... 입장 생성 생략
    if (reconnecting) roomDao.insertActivity(UUID.randomUUID(), roomId, userId, "RECONNECTED", now);
    // ... 응답 생략
  }
}
```
