# RoomReplyRequest.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/dto/request/RoomReplyRequest.java) · [전체 변경 기록](../README.md)

답변의 공백과 200자 길이 제한을 검증한다.

이전 위치는 `backend/src/main/java/com/wuxiamate/room/RoomNoticeService.java 내부 ReplyRequest`이다.

```java
// 추가 — 중첩 타입을 분리
package com.wuxiamate.room.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RoomReplyRequest(@NotBlank @Size(max = 200) String text) {
}
```
