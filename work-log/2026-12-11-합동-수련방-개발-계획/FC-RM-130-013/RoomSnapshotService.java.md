# RoomSnapshotService.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomSnapshotService.java)

스냅숏에 현재 방의 닉네임 규칙을 함께 반환한다.

```java
public class RoomSnapshotService {
  public RoomSnapshot snapshot(UUID roomId, UUID userId) {
    // ... 방과 자리 조회 생략
    return new RoomSnapshot(summary, room.version(), hostNickname, room.nicknameRule(), roomDao.findPinnedNotice(roomId).orElse(null),
        studying, achieved, seats);
  }
}
```
