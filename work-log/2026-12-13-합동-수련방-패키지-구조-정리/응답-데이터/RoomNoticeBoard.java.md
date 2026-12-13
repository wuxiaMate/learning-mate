# RoomNoticeBoard.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/dto/response/RoomNoticeBoard.java) · [전체 변경 기록](../README.md)

방 안내와 공지·답변을 하나의 응답으로 반환한다. 응답에 종속된 Notice와 Reply를 함께 옮겼다.

이전 위치는 `backend/src/main/java/com/wuxiamate/room/RoomNoticeService.java 내부 Board`이다.

```java
// 추가 — 중첩 타입을 분리
package com.wuxiamate.room.dto.response;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record RoomNoticeBoard(RoomSummary room, String nicknameRule, String hostNickname, boolean owned, UUID myMemberId,
		List<Notice> notices) {
	public record Notice(UUID id, String author, String text, boolean pinned, Instant createdAt, int version,
			List<Reply> replies) {
	}

	public record Reply(UUID id, UUID noticeId, boolean mine, String author, String text, Instant createdAt) {
	}
}
```
