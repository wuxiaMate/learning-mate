# RoomSnapshot.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomSnapshot.java)

오늘 순공과 상태를 제공하는 응답에 최신 공지를 별도로 담아 고정 글과 함께 표시할 수 있게 했다.

## 주요 구현

```java
package com.wuxiamate.room;
// 기존 구현 생략
import java.util.List;
import java.util.UUID;

public record RoomSnapshot(RoomSummary room, int roomVersion, String hostNickname, String nicknameRule, String pinnedNotice,
// 수정
		String latestNotice, int studyingCount, int achievedCount, List<Seat> seats) {
	public record Seat(UUID id, String nickname, String statusMessage, boolean host, boolean me,
			RoomSeatChoice.Mode displayMode, RoomSeatChoice.PetLook petLook, long todaySeconds, State state, int version) {
		Seat disconnecting() {
			return new Seat(id, nickname, statusMessage, host, me, displayMode, petLook, todaySeconds, State.DISCONNECTING, version);
// 기존 구현 생략
}
```
