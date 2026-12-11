# StartFocusSessionRequest.java

계획 ID와 선택적인 기기 정보를 모두 받는다. [원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/dto/request/StartFocusSessionRequest.java)

```java
// 수정
package com.wuxiamate.focus.dto.request;
// … 기존 구현 생략

// 수정
import java.time.OffsetDateTime;
import java.util.UUID;
// … 기존 구현 생략

// 수정
import com.wuxiamate.focus.enums.SessionKind;
import com.wuxiamate.focus.enums.SessionPlace;
import com.wuxiamate.global.validation.TextLength;
// … 기존 구현 생략

// 수정
import jakarta.validation.constraints.Max;
// … 기존 구현 생략

// 수정
public record StartFocusSessionRequest(
		@NotNull UUID clientKey,
		@NotNull UUID clientDeviceId,
		@NotNull SessionKind kind,
		@NotBlank @TextLength(max = 100) String title,
		@Min(60) @Max(10800) Integer targetSeconds,
		@NotNull SessionPlace placeCode,
		@NotNull OffsetDateTime startedAt,
		@Pattern(regexp = "PC_WEB|MOBILE_WEB") String clientPlatform,
		@Size(max = 40) String clientAppVersion,
		UUID planId) {
}
```
