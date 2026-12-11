# AutoEndedFocusSessionResponse.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/dto/response/AutoEndedFocusSessionResponse.java)

## 역할과 변경 내용

자동 종료 결과에 표시할 세션 제목과 회차, 시각, 순공과 종료 사유를 전달한다.

## 핵심 코드

```java
// 추가
package com.wuxiamate.focus.dto.response;

import java.time.Instant;
import java.util.UUID;

import com.wuxiamate.focus.dto.FocusSession;

public record AutoEndedFocusSessionResponse(
		UUID id,
		String title,
		int roundNo,
		Integer targetSeconds,
		int focusSeconds,
		Instant startedAt,
		Instant endedAt,
		String endReason) {

	public static AutoEndedFocusSessionResponse from(FocusSession session) {
		return new AutoEndedFocusSessionResponse(session.getId(), session.getTitle(), session.getRoundNo(),
				session.getTargetSeconds(), session.getFocusSeconds(), session.getStartedAt(), session.getEndedAt(),
				session.getEndReason());
	}
}
```
