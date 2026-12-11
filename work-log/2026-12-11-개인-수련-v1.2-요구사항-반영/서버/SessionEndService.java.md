# SessionEndService.java

탈퇴 시 연결 공백을 제외해 수련을 종료하고, 결과·계획 이동·보상을 같은 트랜잭션에서 확정한다. [원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/service/SessionEndService.java)

```java
package com.wuxiamate.focus.service;
public class SessionEndService {

// ... 기존 구현 생략

// 추가 또는 수정
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.growth.service.SessionRewardService;
import com.wuxiamate.user.dao.UserDao;
import com.wuxiamate.plan.service.PlanShiftService;

import lombok.RequiredArgsConstructor;

@Service

// ... 기존 구현 생략

// 추가 또는 수정
	private final FocusSessionDao focusSessionDao;
	private final SessionEventDao sessionEventDao;
	private final SessionResultService sessionResultService;
	private final SessionRewardService sessionRewardService;
	private final PlanShiftService planShiftService;
	private final AppTime appTime;

	@Transactional
	public EndFocusSessionResponse end(UUID userId, UUID sessionId, EndFocusSessionRequest request) {

// ... 기존 구현 생략

// 추가 또는 수정
		saveEnd(session, endedAt, seq + 1, EventSource.SYSTEM, endForPause ? "PAUSE_TIMEOUT" : "CONNECTION_LOST");
		sessionRewardService.settle(userId, sessionId);
	}

	@Transactional
	public void endForWithdrawal(UUID userId, Instant now) {
		var active = focusSessionDao.findActive(userId);
		if (active.isEmpty()) {
			return;
		}
		FocusSession session = findOwnedForUpdate(userId, active.get().getId());
		if (session.getStatus() != SessionStatus.ACTIVE) {
			return;
		}
		Instant endedAt = now.isBefore(session.getStartedAt()) ? session.getStartedAt() : now;
		SessionEvent latest = sessionEventDao.findLatest(session.getId()).orElseThrow();
		int seq = insertGapIfNeeded(session, endedAt, latest, now);
		saveEnd(session, endedAt, seq + 1, EventSource.USER, "USER");
		sessionRewardService.settle(userId, session.getId());
	}

	private FocusSession findOwnedForUpdate(UUID userId, UUID sessionId) {
		// 정산·입관과 같은 순서로 사용자 행을 먼저 잠근다.
		userDao.findByIdForUpdate(userId)
				.orElseThrow(() -> new BusinessException(ErrorCode.SESSION_NOT_FOUND));

// ... 기존 구현 생략

// 추가 또는 수정
		if (endedAt.isBefore(latest.getOccurredAt()) || requestedAt.isAfter(now.plusSeconds(MAX_FUTURE_SECONDS))) {
			throw new BusinessException(ErrorCode.INVALID_EVENT_TIME);
		}

		int seq = insertGapIfNeeded(session, endedAt, latest, now);
		saveEnd(session, endedAt, seq + 1, EventSource.USER, "USER");
		return settle(focusSessionDao.findById(sessionId).orElseThrow());
	}

	private int insertGapIfNeeded(FocusSession session, Instant endedAt, SessionEvent latest, Instant now) {
		int seq = latest.getSeq();
		Instant lastSeen = session.getLastSeenAt();
		Instant gapStart = latest.getOccurredAt().isAfter(lastSeen) ? latest.getOccurredAt() : lastSeen;
		if (SessionTimeCalculator.hasConnectionGap(lastSeen, endedAt) && gapStart.isBefore(endedAt)
				&& session.getCurrentState() != SessionState.PAUSED) {
			sessionEventDao.insert(SessionEvent.record(session.getId(), UUID.randomUUID(), ++seq, EventType.PAUSE,
					EventSource.SYSTEM, EventReason.CONNECTION_GAP, gapStart, now));
		}
		return seq;
	}

	private void saveEnd(FocusSession session, Instant endedAt, int seq, EventSource source, String endReason) {
		UUID sessionId = session.getId();

// ... 기존 구현 생략

// 추가 또는 수정

		// 초로 내린 구간 경계가 실제 1초 미만 수련을 1초로 만들지 않게 한다.
		SessionStatus status = endedAt.isBefore(session.getStartedAt().plusSeconds(1))
				? SessionStatus.DISCARDED : SessionStatus.ENDED;
		int pushed = 0;
		if (status == SessionStatus.ENDED) {
			sessionResultService.saveResult(sessionId, endedAt);
			pushed = planShiftService.shift(session, endedAt, now);
		}
		focusSessionDao.markEnded(sessionId, status, endedAt, endReason, pushed, appTime.now());
	}

	private EndFocusSessionResponse settle(FocusSession session) {
		return EndFocusSessionResponse.from(session, sessionRewardService.settle(session.getUserId(), session.getId()));
```
