# RoomSnapshotService.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomSnapshotService.java)

유예 중인 자리에는 끊김 상태를 표시하고 수련 중 집계에서 제외한다.

```java
public class RoomSnapshotService {
  public RoomSnapshot snapshot(UUID roomId, UUID userId) {
    // ... 권한과 날짜 범위 확인 생략
    var disconnecting = roomPresence.disconnecting(roomId);
    var seats = roomDao.listSeats(roomId, userId, today.from(), today.to()).stream()
        .map(seat -> seat.state() != RoomSnapshot.State.OFFLINE && disconnecting.contains(seat.id())
            ? seat.disconnecting() : seat)
        .toList(); // 수정
    // ... 응답 생략
  }
}
```
