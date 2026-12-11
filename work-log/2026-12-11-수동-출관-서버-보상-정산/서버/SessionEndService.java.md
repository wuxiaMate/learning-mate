# SessionEndService.java

사용자 행을 세션 행보다 먼저 잠근다. 두 수동 출관 경로에서 결과 확정과 보상 정산을 같은 트랜잭션으로 처리하고, 종료 재시도는 저장된 판정을 반환한다. [원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/service/SessionEndService.java)

```java
// 수정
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

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class SessionEndService {
	private static final long MAX_FUTURE_SECONDS = 60;

	private final UserDao userDao;
	private final FocusSessionDao focusSessionDao;
	private final SessionEventDao sessionEventDao;
	private final SessionResultService sessionResultService;
	private final SessionRewardService sessionRewardService;
	private final AppTime appTime;

	@Transactional
	public EndFocusSessionResponse end(UUID userId, UUID sessionId, EndFocusSessionRequest request) {
		FocusSession session = findOwnedForUpdate(userId, sessionId);
		if (!session.getClientDeviceId().equals(request.clientDeviceId().toString())) {
			throw new BusinessException(ErrorCode.SESSION_ON_OTHER_DEVICE);
		}
		return finish(session, request.endedAt().toInstant());
	}

	@Transactional
	public EndFocusSessionResponse endFromOtherDevice(UUID userId, UUID sessionId, UUID clientDeviceId) {
		FocusSession session = findOwnedForUpdate(userId, sessionId);
		if (session.getClientDeviceId().equals(clientDeviceId.toString())) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		}
		return finish(session, null);
	}

	private FocusSession findOwnedForUpdate(UUID userId, UUID sessionId) {
		// 정산·입관과 같은 순서로 사용자 행을 먼저 잠근다.
		userDao.findByIdForUpdate(userId)
				.orElseThrow(() -> new BusinessException(ErrorCode.SESSION_NOT_FOUND));
		return focusSessionDao.findOwnedForUpdate(userId, sessionId)
				.orElseThrow(() -> new BusinessException(ErrorCode.SESSION_NOT_FOUND));
	}

	private EndFocusSessionResponse finish(FocusSession session, Instant clientEndedAt) {
		if (session.getStatus() != SessionStatus.ACTIVE) {
			return settle(session);
		}

		UUID sessionId = session.getId();
		Instant now = appTime.now();
		SessionEvent latest = sessionEventDao.findLatest(sessionId).orElseThrow();
		// 다른 기기 출관은 서버 시각과 마지막 저장 이벤트 중 늦은 시각을 사용한다.
		Instant serverEndedAt = latest.getOccurredAt().isAfter(now) ? latest.getOccurredAt() : now;
		Instant requestedAt = clientEndedAt == null ? serverEndedAt : clientEndedAt;
		Instant endedAt = requestedAt.truncatedTo(ChronoUnit.MICROS);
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
		return settle(focusSessionDao.findById(sessionId).orElseThrow());
	}

	private EndFocusSessionResponse settle(FocusSession session) {
		return EndFocusSessionResponse.from(session, sessionRewardService.settle(session.getUserId(), session.getId()));
	}
}
```
