# RoomActivityPage.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/dto/response/RoomActivityPage.java) · [전체 변경 기록](../README.md)

방 활동과 다음 페이지 조회 기준을 반환한다. 응답에 종속된 Item도 함께 옮겼다.

이전 위치는 `backend/src/main/java/com/wuxiamate/room/RoomActivityService.java 내부 Page`이다.

```java
// 추가 — 중첩 타입을 분리
package com.wuxiamate.room.dto.response;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record RoomActivityPage(List<Item> items, UUID nextBeforeId) {
	public record Item(UUID id, String type, String nickname, Instant occurredAt) {
	}
}
```
