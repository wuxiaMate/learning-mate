# RoomSummary.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/dto/response/RoomSummary.java) · [전체 변경 기록](../README.md)

입장 전에 공개하는 방 요약 정보를 모은다. 방 목록과 초대 링크 조회가 같은 응답을 쓴다.

이전 위치는 `backend/src/main/java/com/wuxiamate/room/RoomSummary.java`이다.

```java
// 수정 — 패키지와 참조 경로 반영
package com.wuxiamate.room.dto.response;

import java.util.UUID;

import com.wuxiamate.room.enums.RoomCategory;

/** Public directory card, limited to information visible before joining. */
public record RoomSummary(UUID id, String name, RoomCategory category, int goalMinutes, int capacity,
		String description, boolean passwordProtected, int memberCount, int studyingCount, boolean member) {
}
```
