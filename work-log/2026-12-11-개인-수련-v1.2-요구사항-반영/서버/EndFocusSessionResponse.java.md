# EndFocusSessionResponse.java

수동 출관 응답에 이동한 계획 건수를 포함한다. [원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/dto/response/EndFocusSessionResponse.java)

```java
package com.wuxiamate.focus.dto.response;
public record EndFocusSessionResponse(

// ... 기존 구현 생략

// 추가 또는 수정
		int awaySeconds,
		int unknownSeconds,
		int pausedSeconds,
		int awayCount,
		int pushedPlanCount,
		SessionRewardResponse reward) {

	public static EndFocusSessionResponse from(FocusSession session, SessionRewardResponse reward) {
		return new EndFocusSessionResponse(session.getId(), session.getStatus(), session.getStartedAt(),
				session.getEndedAt(), session.getEndReason(), orZero(session.getFocusSeconds()),
				orZero(session.getAwaySeconds()), orZero(session.getUnknownSeconds()), orZero(session.getPausedSeconds()),
				orZero(session.getAwayCount()), session.getPushedPlanCount(), reward);
	}

	private static int orZero(Integer value) {
		return value == null ? 0 : value;
```
