package com.wuxiamate.focus.service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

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
	private final PlanShiftService planShiftService;
	private final AppTime appTime;
	private final ApplicationEventPublisher focusEvents;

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

	@Transactional
	public void endExpired(UUID userId, UUID sessionId, Instant cutoff) {
		FocusSession session = findOwnedForUpdate(userId, sessionId);
		if (session.getStatus() != SessionStatus.ACTIVE) {
			return;
		}
		Instant lastSeen = session.getLastSeenAt();
		Instant pauseStarted = session.getStateChangedAt();
		boolean pauseExpired = session.getCurrentState() == SessionState.PAUSED && pauseStarted.isBefore(cutoff);
		boolean connectionExpired = lastSeen.isBefore(cutoff);
		if (!pauseExpired && !connectionExpired) {
			return;
		}

		// 둘 다 넘겼으면 먼저 만료된 기준을 사용한다. 동률은 일시정지 종료로 기록한다.
		boolean endForPause = pauseExpired && (!connectionExpired || !pauseStarted.isAfter(lastSeen));
		Instant endedAt = endForPause ? pauseStarted : lastSeen;
		// 클라이언트의 시작 시각이 서버의 첫 수신보다 늦으면 시작점에서 폐기한다.
		if (endedAt.isBefore(session.getStartedAt())) {
			endedAt = session.getStartedAt();
		}
		int seq = sessionEventDao.findLatest(sessionId).orElseThrow().getSeq();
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
		Instant now = appTime.now();
		sessionEventDao.insert(SessionEvent.record(sessionId, UUID.randomUUID(), seq, EventType.END,
				source, null, endedAt, now));

		// 초로 내린 구간 경계가 실제 1초 미만 수련을 1초로 만들지 않게 한다.
		SessionStatus status = endedAt.isBefore(session.getStartedAt().plusSeconds(1))
				? SessionStatus.DISCARDED : SessionStatus.ENDED;
		int pushed = 0;
		if (status == SessionStatus.ENDED) {
			sessionResultService.saveResult(sessionId, endedAt);
			pushed = planShiftService.shift(session, endedAt, now);
		}
		focusSessionDao.markEnded(sessionId, status, endedAt, endReason, pushed, appTime.now());
		focusEvents.publishEvent(new FocusStateChanged(session.getUserId()));
	}

	private EndFocusSessionResponse settle(FocusSession session) {
		return EndFocusSessionResponse.from(session, sessionRewardService.settle(session.getUserId(), session.getId()));
	}
}
