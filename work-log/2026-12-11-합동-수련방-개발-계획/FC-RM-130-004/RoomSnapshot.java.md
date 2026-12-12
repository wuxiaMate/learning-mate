# RoomSnapshot.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomSnapshot.java)

수련방 상태, 고정 공지, 수련 중·목표 달성 인원과 자리를 응답으로 정의한다.

```java
import java.util.List;
import java.util.UUID;

public record RoomSnapshot(RoomSummary room, String hostNickname, String pinnedNotice,
		int studyingCount, int achievedCount, List<Seat> seats) {
	public record Seat(UUID id, String nickname, String statusMessage, boolean host, boolean me,
			RoomSeatChoice.Mode displayMode, RoomSeatChoice.PetLook petLook, long todaySeconds, State state, int version) {
	} // 추가
	// ... 상태 enum 생략
}
```
