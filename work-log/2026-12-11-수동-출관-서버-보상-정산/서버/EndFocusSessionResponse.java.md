# EndFocusSessionResponse.java

종료 시각·시간 합계와 함께 기존 서버 보상 응답을 반환한다. [원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/dto/response/EndFocusSessionResponse.java)

```java
// 수정
package com.wuxiamate.focus.dto.response;

import java.time.Instant;
import java.util.UUID;

import com.wuxiamate.focus.dto.FocusSession;
import com.wuxiamate.focus.enums.SessionStatus;
import com.wuxiamate.growth.dto.response.SessionRewardResponse;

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
		int awayCount,
		SessionRewardResponse reward) {

	public static EndFocusSessionResponse from(FocusSession session, SessionRewardResponse reward) {
		return new EndFocusSessionResponse(session.getId(), session.getStatus(), session.getStartedAt(),
				session.getEndedAt(), session.getEndReason(), orZero(session.getFocusSeconds()),
				orZero(session.getAwaySeconds()), orZero(session.getUnknownSeconds()), orZero(session.getPausedSeconds()),
				orZero(session.getAwayCount()), reward);
	}

	private static int orZero(Integer value) {
		return value == null ? 0 : value;
	}
}
```
