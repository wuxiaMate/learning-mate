# EndFocusSessionFromOtherDeviceRequest.java

다른 기기 출관 요청은 요청 기기 UUID를 받는다. [원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/dto/request/EndFocusSessionFromOtherDeviceRequest.java)

```java
// 추가 또는 수정
package com.wuxiamate.focus.dto.request;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;

public record EndFocusSessionFromOtherDeviceRequest(@NotNull UUID clientDeviceId) {
}
```
