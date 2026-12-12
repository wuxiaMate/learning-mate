# SessionEndService.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/service/SessionEndService.java)

수련 종료 결과가 저장되면 알림을 발행해 다른 멤버의 타이머를 멈춘다.

## 주요 구현

```java
package com.wuxiamate.focus.service;
// 기존 구현 생략
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

// 수정
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.focus.calculator.SessionTimeCalculator;
import com.wuxiamate.focus.dao.FocusSessionDao;
import com.wuxiamate.focus.dao.SessionEventDao;
import com.wuxiamate.focus.dto.FocusSession;
import com.wuxiamate.focus.dto.SessionEvent;
import com.wuxiamate.focus.dto.request.EndFocusSessionRequest;
import com.wuxiamate.focus.dto.response.EndFocusSessionResponse;
import com.wuxiamate.focus.enums.EventReason;
import com.wuxiamate.focus.enums.EventSource;
import com.wuxiamate.focus.enums.EventType;
import com.wuxiamate.focus.enums.SessionState;
import com.wuxiamate.focus.enums.SessionStatus;
import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.growth.service.SessionRewardService;
import com.wuxiamate.user.dao.UserDao;
import com.wuxiamate.plan.service.PlanShiftService;
// 기존 구현 생략
import lombok.RequiredArgsConstructor;
// 기존 구현 생략
@Service
@RequiredArgsConstructor
public class SessionEndService {
// 기존 구현 생략
	private final SessionResultService sessionResultService;
	private final SessionRewardService sessionRewardService;
	private final PlanShiftService planShiftService;
	private final AppTime appTime;
// 수정
	private final ApplicationEventPublisher focusEvents;

	@Transactional
	public EndFocusSessionResponse end(UUID userId, UUID sessionId, EndFocusSessionRequest request) {
		FocusSession session = findOwnedForUpdate(userId, sessionId);
// 기존 구현 생략
	private void saveEnd(FocusSession session, Instant endedAt, int seq, EventSource source, String endReason) {
		UUID sessionId = session.getId();
		Instant now = appTime.now();
// 기존 구현 생략
			sessionResultService.saveResult(sessionId, endedAt);
			pushed = planShiftService.shift(session, endedAt, now);
		}
		focusSessionDao.markEnded(sessionId, status, endedAt, endReason, pushed, appTime.now());
// 수정
		focusEvents.publishEvent(new FocusStateChanged(session.getUserId()));
	}

	private EndFocusSessionResponse settle(FocusSession session) {
		return EndFocusSessionResponse.from(session, sessionRewardService.settle(session.getUserId(), session.getId()));
// 기존 구현 생략
}
```
