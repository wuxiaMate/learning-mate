# EndFocusSessionRequest.java

종료 시각이 있는 요청만 받아요. [원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/dto/request/EndFocusSessionRequest.java)

```java
// 추가 또는 수정
package com.wuxiamate.focus.dto.request;

import java.time.OffsetDateTime;

import jakarta.validation.constraints.NotNull;

public record EndFocusSessionRequest(@NotNull OffsetDateTime endedAt) {
}
```
