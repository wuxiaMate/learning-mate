# StartFocusSessionResponse.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/dto/response/StartFocusSessionResponse.java)

진행 중 조회 응답에만 focusSecondsSoFar를 포함한다.

```java
// 수정 또는 추가
package com.wuxiamate.focus.dto.response;

import java.time.Instant;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.wuxiamate.focus.dto.FocusSession;
import com.wuxiamate.focus.enums.SessionKind;
import com.wuxiamate.focus.enums.SessionPlace;
import com.wuxiamate.focus.enums.SessionState;
import com.wuxiamate.focus.enums.SessionStatus;
import com.wuxiamate.focus.service.FocusSessionService.ActiveResult;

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
		Instant lastSeenAt,
		@JsonInclude(JsonInclude.Include.NON_NULL) Integer focusSecondsSoFar) {

	public static StartFocusSessionResponse from(FocusSession session) {
		return from(session, null);
	}

	public static StartFocusSessionResponse fromActive(ActiveResult result) {
		return from(result.session(), result.focusSecondsSoFar());
	}

	private static StartFocusSessionResponse from(FocusSession session, Integer focusSecondsSoFar) {
		return new StartFocusSessionResponse(
				session.getId(), session.getRoundNo(), session.getKind(), session.getStatus(),
				session.getCurrentState(), session.getTitle(), session.getTargetSeconds(),
				session.getPlaceCode(), session.getStartedAt(), session.getLastSeenAt(), focusSecondsSoFar);
	}
}
```
