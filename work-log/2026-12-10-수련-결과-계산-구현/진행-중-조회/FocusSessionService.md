# FocusSessionService.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/service/FocusSessionService.java)

같은 기기의 활성 세션과 현재 시점의 순공을 한 결과로 전달한다.

```java
// 수정 또는 추가
package com.wuxiamate.focus.service;

import java.util.Optional;
import java.util.UUID;

import com.wuxiamate.focus.dto.request.StartFocusSessionRequest;
import com.wuxiamate.focus.dto.FocusSession;

public interface FocusSessionService {

	record StartResult(FocusSession session, boolean created) {
	}

	record ActiveResult(FocusSession session, int focusSecondsSoFar) {
	}

	Optional<ActiveResult> active(UUID userId, UUID clientDeviceId);

	FocusSession autoEnded(UUID userId, UUID sessionId);

	StartResult start(UUID userId, StartFocusSessionRequest request);
}
```
