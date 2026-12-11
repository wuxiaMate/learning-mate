# StartFocusSessionResponse.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/dto/response/StartFocusSessionResponse.java)

## 역할과 변경 내용

입관 응답에 마지막 수신 시각을 추가하고 활성 조회에서도 같은 세션 정보 형식을 사용한다.

## 핵심 코드

```java
// 수정 또는 추가
package com.wuxiamate.focus.dto.response;

import java.time.Instant;
import java.util.UUID;

import com.wuxiamate.focus.dto.FocusSession;
import com.wuxiamate.focus.enums.SessionKind;
import com.wuxiamate.focus.enums.SessionPlace;
import com.wuxiamate.focus.enums.SessionState;
import com.wuxiamate.focus.enums.SessionStatus;

public record StartFocusSessionResponse(
		UUID id,
		int roundNo,
		SessionKind kind,
		SessionStatus status,
		SessionState currentState,
		String title,
		Integer targetSeconds,
		SessionPlace placeCode,
		Instant startedAt,
		Instant lastSeenAt) {

	public static StartFocusSessionResponse from(FocusSession session) {
		return new StartFocusSessionResponse(
				session.getId(), session.getRoundNo(), session.getKind(), session.getStatus(),
				session.getCurrentState(), session.getTitle(), session.getTargetSeconds(),
				session.getPlaceCode(), session.getStartedAt(), session.getLastSeenAt());
	}
}
```
