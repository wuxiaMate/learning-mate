# EndFocusSessionResponse.java

상태와 종료 사유, 확정된 시간 합계를 응답에 담아요. [원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/dto/response/EndFocusSessionResponse.java)

```java
// 추가 또는 수정
package com.wuxiamate.focus.dto.response;

import java.time.Instant;
import java.util.UUID;

import com.wuxiamate.focus.dto.FocusSession;
import com.wuxiamate.focus.enums.SessionStatus;

public record EndFocusSessionResponse(
		UUID id,
		SessionStatus status,
		Instant startedAt,
		Instant endedAt,
		String endReason,
		int focusSeconds,
		int awaySeconds,
		int unknownSeconds,
		int pausedSeconds,
		int awayCount) {

	public static EndFocusSessionResponse from(FocusSession session) {
		return new EndFocusSessionResponse(session.getId(), session.getStatus(), session.getStartedAt(),
				session.getEndedAt(), session.getEndReason(), orZero(session.getFocusSeconds()),
				orZero(session.getAwaySeconds()), orZero(session.getUnknownSeconds()), orZero(session.getPausedSeconds()),
				orZero(session.getAwayCount()));
	}

	private static int orZero(Integer value) {
		return value == null ? 0 : value;
	}
}
```
