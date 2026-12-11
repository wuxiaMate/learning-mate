# SessionEventsRequest.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/dto/request/SessionEventsRequest.java)

기기 UUID와 최대 50개 이벤트의 ID·종류·출처·시각을 받아 검증한다. 빈 배열은 하트비트로 쓴다.

```java
// 추가
package com.wuxiamate.focus.dto.request;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import com.wuxiamate.focus.enums.EventReason;
import com.wuxiamate.focus.enums.EventSource;
import com.wuxiamate.focus.enums.EventType;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SessionEventsRequest(
		@NotNull UUID clientDeviceId,
		@NotNull @Size(max = 50) List<@NotNull @Valid Event> events) {

	public record Event(
			@NotNull UUID eventId,
			@NotNull EventType type,
			@NotNull EventSource source,
			EventReason reason,
			@NotNull OffsetDateTime occurredAt) {
	}
}
```
