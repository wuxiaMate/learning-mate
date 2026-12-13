# RoomSnapshot.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/dto/response/RoomSnapshot.java) · [전체 변경 기록](../README.md)

방 내 실시간 자리 상태와 목표 달성 인원을 표현한다. 스냅숏 서비스가 연결 끊김 상태를 표시할 때 쓰는 disconnecting을 공개했다.

이전 위치는 `backend/src/main/java/com/wuxiamate/room/RoomSnapshot.java`이다.

```java
// 수정 — 패키지와 참조 경로 반영
package com.wuxiamate.room.dto.response;

import java.util.List;
import java.util.UUID;

import com.wuxiamate.room.dto.RoomSeatChoice;

public record RoomSnapshot(RoomSummary room, int roomVersion, String hostNickname, String nicknameRule, String pinnedNotice,
		String latestNotice, int studyingCount, int achievedCount, List<Seat> seats) {
	public record Seat(UUID id, String nickname, String statusMessage, boolean host, boolean me,
			RoomSeatChoice.Mode displayMode, RoomSeatChoice.PetLook petLook, long todaySeconds, State state, int version) {
		public Seat disconnecting() {
			return new Seat(id, nickname, statusMessage, host, me, displayMode, petLook, todaySeconds, State.DISCONNECTING, version);
		}
	}

	public enum State {
		STUDYING, AWAY, IDLE, DISCONNECTING, OFFLINE
	}
}
```
