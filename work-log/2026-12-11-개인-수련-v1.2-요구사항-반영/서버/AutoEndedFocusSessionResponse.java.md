# AutoEndedFocusSessionResponse.java

자동 종료 결과에 서버 보상·상태·계획 이동 건수를 포함한다. [원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/dto/response/AutoEndedFocusSessionResponse.java)

```java
// 추가 또는 수정
import java.time.Instant;
import java.util.UUID;

import com.wuxiamate.focus.dto.FocusSession;
import com.wuxiamate.focus.enums.SessionStatus;
import com.wuxiamate.growth.dto.response.SessionRewardResponse;

public record AutoEndedFocusSessionResponse(
		UUID id,
		String title,

// ... 기존 구현 생략

// 추가 또는 수정
		Integer targetSeconds,
		int focusSeconds,
		Instant startedAt,
		Instant endedAt,
		String endReason,
		SessionStatus status,
		Integer awaySeconds,
		Integer unknownSeconds,
		int pushedPlanCount,
		SessionRewardResponse reward) {

	public static AutoEndedFocusSessionResponse from(FocusSession session, SessionRewardResponse reward) {
		return new AutoEndedFocusSessionResponse(session.getId(), session.getTitle(), session.getRoundNo(),
				session.getTargetSeconds(), session.getFocusSeconds(), session.getStartedAt(), session.getEndedAt(),
				session.getEndReason(), session.getStatus(), session.getAwaySeconds(),
				session.getUnknownSeconds(), session.getPushedPlanCount(), reward);
	}
}
```
