# RoomSnapshot.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomSnapshot.java)

방 설정과 입장 안내에 필요한 닉네임 규칙을 상세 응답에 추가한다.

```java
public record RoomSnapshot(RoomSummary room, int roomVersion, String hostNickname, String nicknameRule, String pinnedNotice,
    int studyingCount, int achievedCount, List<Seat> seats) {
  // ... 자리 선언 생략
}
```
