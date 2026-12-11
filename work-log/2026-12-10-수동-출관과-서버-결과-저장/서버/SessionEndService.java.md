# SessionEndService.java

계정 소유 세션을 잠그고, 연결 공백과 종료 이벤트를 기록한 뒤 결과를 한 트랜잭션에서 확정해요. [원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/service/SessionEndService.java)

```java
// 추가 또는 수정
package com.wuxiamate.focus.service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.focus.calculator.SessionTimeCalculator;
import com.wuxiamate.focus.dao.FocusSessionDao;
import com.wuxiamate.focus.dao.SessionEventDao;
import com.wuxiamate.focus.dto.FocusSession;
import com.wuxiamate.focus.dto.SessionEvent;
import com.wuxiamate.focus.dto.request.EndFocusSessionRequest;
import com.wuxiamate.focus.enums.EventReason;
import com.wuxiamate.focus.enums.EventSource;
import com.wuxiamate.focus.enums.EventType;
import com.wuxiamate.focus.enums.SessionState;
import com.wuxiamate.focus.enums.SessionStatus;
import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.time.AppTime;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class SessionEndService {
	private static final long MAX_FUTURE_SECONDS = 60;

	private final FocusSessionDao focusSessionDao;
	private final SessionEventDao sessionEventDao;
	private final SessionResultService sessionResultService;
	private final AppTime appTime;

	@Transactional
	public FocusSession end(UUID userId, UUID sessionId, EndFocusSessionRequest request) {
		FocusSession session = focusSessionDao.findOwnedForUpdate(userId, sessionId)
				.orElseThrow(() -> new BusinessException(ErrorCode.SESSION_NOT_FOUND));
		if (session.getStatus() != SessionStatus.ACTIVE) {
			return session;
		}

		Instant now = appTime.now();
		Instant requestedAt = request.endedAt().toInstant();
		Instant endedAt = requestedAt.truncatedTo(ChronoUnit.MICROS);
		SessionEvent latest = sessionEventDao.findLatest(sessionId).orElseThrow();
		if (endedAt.isBefore(latest.getOccurredAt()) || requestedAt.isAfter(now.plusSeconds(MAX_FUTURE_SECONDS))) {
			throw new BusinessException(ErrorCode.INVALID_EVENT_TIME);
		}

		int seq = latest.getSeq();
		Instant lastSeen = session.getLastSeenAt();
		Instant gapStart = latest.getOccurredAt().isAfter(lastSeen) ? latest.getOccurredAt() : lastSeen;
		if (SessionTimeCalculator.hasConnectionGap(lastSeen, endedAt) && gapStart.isBefore(endedAt)
				&& session.getCurrentState() != SessionState.PAUSED) {
			sessionEventDao.insert(SessionEvent.record(sessionId, UUID.randomUUID(), ++seq, EventType.PAUSE,
					EventSource.SYSTEM, EventReason.CONNECTION_GAP, gapStart, now));
		}
		sessionEventDao.insert(SessionEvent.record(sessionId, UUID.randomUUID(), seq + 1, EventType.END,
				EventSource.USER, null, endedAt, now));

		// 초로 내린 구간 경계가 실제 1초 미만 수련을 1초로 만들지 않게 한다.
		SessionStatus status = endedAt.isBefore(session.getStartedAt().plusSeconds(1))
				? SessionStatus.DISCARDED : SessionStatus.ENDED;
		if (status == SessionStatus.ENDED) {
			sessionResultService.saveResult(sessionId, endedAt);
		}
		focusSessionDao.markEnded(sessionId, status, endedAt, "USER", appTime.now());
		return focusSessionDao.findById(sessionId).orElseThrow();
	}
}
```
