# StartFocusSessionResponse.java

입관과 활성 조회에서 계획 ID를 유지하고, 활성 조회에 누적 순공을 제공한다. [원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/dto/response/StartFocusSessionResponse.java)

```java
// 수정
package com.wuxiamate.focus.dto.response;
// … 기존 구현 생략

// 수정
import java.time.Instant;
import java.util.UUID;
// … 기존 구현 생략

// 수정
import com.fasterxml.jackson.annotation.JsonInclude;
import com.wuxiamate.focus.dto.FocusSession;
import com.wuxiamate.focus.enums.SessionKind;
import com.wuxiamate.focus.enums.SessionPlace;
// … 기존 구현 생략

// 수정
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
		UUID planId,
		Instant lastSeenAt,
		@JsonInclude(JsonInclude.Include.NON_NULL) Integer focusSecondsSoFar) {

// … 기존 구현 생략

// 수정
	private static StartFocusSessionResponse from(FocusSession session, Integer focusSecondsSoFar) {
		return new StartFocusSessionResponse(
				session.getId(), session.getRoundNo(), session.getKind(), session.getStatus(),
				session.getCurrentState(), session.getTitle(), session.getTargetSeconds(),
				session.getPlaceCode(), session.getStartedAt(), session.getPlanId(), session.getLastSeenAt(), focusSecondsSoFar);
	}
}
```
