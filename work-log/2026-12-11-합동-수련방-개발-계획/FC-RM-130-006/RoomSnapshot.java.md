# RoomSnapshot.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomSnapshot.java)

위임 요청이 화면에서 읽은 버전을 같이 보낼 수 있도록 방 버전을 응답에 포함한다.

```java
public record RoomSnapshot(RoomSummary room, int roomVersion, String hostNickname, String pinnedNotice,
		int studyingCount, int achievedCount, List<Seat> seats) { // 수정
	// ... 자리와 상태 enum 생략
}
```
