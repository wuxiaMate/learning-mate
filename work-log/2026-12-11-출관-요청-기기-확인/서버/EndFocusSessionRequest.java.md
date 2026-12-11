# EndFocusSessionRequest.java

일반 출관 요청에 시작 기기와 비교할 UUID를 추가한다. [원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/dto/request/EndFocusSessionRequest.java)

```java
// 추가 또는 수정
package com.wuxiamate.focus.dto.request;

import java.time.OffsetDateTime;
import java.util.UUID;

import jakarta.validation.constraints.NotNull;

public record EndFocusSessionRequest(@NotNull UUID clientDeviceId, @NotNull OffsetDateTime endedAt) {
}
```
