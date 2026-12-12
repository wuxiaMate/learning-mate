# SessionEventService.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/service/SessionEventService.java)

집중, 자리 비움, 일시정지, 공백 처리를 저장하면 갱신 이벤트를 발행한다. 일반 하트비트로 인한 갱신은 생략한다.

## 주요 구현

```java
package com.wuxiamate.focus.service;
// 기존 구현 생략
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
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
import com.wuxiamate.focus.dto.request.SessionEventsRequest;
import com.wuxiamate.focus.dto.request.SessionEventsRequest.Event;
import com.wuxiamate.focus.enums.EventReason;
import com.wuxiamate.focus.enums.EventSource;
import com.wuxiamate.focus.enums.EventType;
import com.wuxiamate.focus.enums.SessionState;
import com.wuxiamate.focus.enums.SessionStatus;
import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.time.AppTime;
// 기존 구현 생략
import lombok.RequiredArgsConstructor;
// 기존 구현 생략
@Service
@RequiredArgsConstructor
public class SessionEventService {
// 기존 구현 생략

	private final FocusSessionDao focusSessionDao;
	private final SessionEventDao sessionEventDao;
	private final AppTime appTime;
// 수정
	private final ApplicationEventPublisher focusEvents;

	public record Result(SessionState currentState, Instant lastSeenAt) {
	}

// 기존 구현 생략
	public Result record(UUID userId, UUID sessionId, SessionEventsRequest request) {
		// 같은 세션의 이벤트 순번 배정과 상태 갱신을 직렬화한다.
		FocusSession session = focusSessionDao.findOwnedForUpdate(userId, sessionId)
// 기존 구현 생략
			state = SessionState.PAUSED;
			stateChangedAt = gapStart;
		}
		focusSessionDao.updateEventState(sessionId, state, stateChangedAt, receivedAt);
// 수정
		if (!pending.isEmpty() || gapPending) focusEvents.publishEvent(new FocusStateChanged(userId));
		return new Result(state, receivedAt);
	}

	private List<Event> distinctNewEvents(UUID sessionId, List<Event> events) {
// 기존 구현 생략
}
```
