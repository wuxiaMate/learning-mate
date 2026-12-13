# RoomNoticePinRequest.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/dto/request/RoomNoticePinRequest.java) · [전체 변경 기록](../README.md)

공지 고정 여부와 변경 대상 버전을 받는다.

이전 위치는 `backend/src/main/java/com/wuxiamate/room/RoomNoticeService.java 내부 PinRequest`이다.

```java
// 추가 — 중첩 타입을 분리
package com.wuxiamate.room.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record RoomNoticePinRequest(@NotNull Boolean pinned, @NotNull @Min(0) Integer version) {
}
```
