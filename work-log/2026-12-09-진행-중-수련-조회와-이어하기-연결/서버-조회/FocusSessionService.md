# FocusSessionService.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/service/FocusSessionService.java)

## 역할과 변경 내용

입관 서비스 계약에 읽기 전용 활성 세션과 자동 종료 결과 조회를 추가한다.

## 핵심 코드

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

	Optional<FocusSession> active(UUID userId, UUID clientDeviceId);

	FocusSession autoEnded(UUID userId, UUID sessionId);

	StartResult start(UUID userId, StartFocusSessionRequest request);
}
```
