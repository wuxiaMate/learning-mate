package com.wuxiamate.focus.service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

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

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class SessionEventService {
	private static final long MAX_FUTURE_SECONDS = 60;
	private static final Set<EventReason> UNKNOWN_REASONS =
			Set.of(EventReason.LOW_LIGHT, EventReason.OCCLUDED, EventReason.CAMERA_LOST, EventReason.OTHER);
	// 연결 공백(CONNECTION_GAP)은 서버만 기록하므로 요청에서는 받지 않는다.
	private static final Set<EventReason> PAUSE_REASONS = Set.of(EventReason.OFFLINE, EventReason.HIDDEN,
			EventReason.PHONE_USE, EventReason.HEAD_DOWN, EventReason.EYES_CLOSED,
			EventReason.FACE_HIDDEN);

	private final FocusSessionDao focusSessionDao;
	private final SessionEventDao sessionEventDao;
	private final AppTime appTime;
	private final ApplicationEventPublisher focusEvents;

	public record Result(SessionState currentState, Instant lastSeenAt) {
	}

	@Transactional
	public Result record(UUID userId, UUID sessionId, SessionEventsRequest request) {
		// 같은 세션의 이벤트 순번 배정과 상태 갱신을 직렬화한다.
		FocusSession session = focusSessionDao.findOwnedForUpdate(userId, sessionId)
				.orElseThrow(() -> new BusinessException(ErrorCode.SESSION_NOT_FOUND));
		if (!session.getClientDeviceId().equals(request.clientDeviceId().toString())) {
			throw new BusinessException(ErrorCode.SESSION_ON_OTHER_DEVICE);
		}

		List<Event> pending = distinctNewEvents(sessionId, request.events());
		if (session.getStatus() != SessionStatus.ACTIVE) {
			if (!request.events().isEmpty() && pending.isEmpty()) {
				return new Result(session.getCurrentState(), session.getLastSeenAt());
			}
			throw new BusinessException(ErrorCode.SESSION_ALREADY_ENDED);
		}

		Instant now = appTime.now().truncatedTo(ChronoUnit.MICROS);
		Instant previous = session.getLastSeenAt();
		Instant receivedAt = now.isAfter(previous) ? now : previous;
		SessionEvent latest = sessionEventDao.findLatest(sessionId).orElseThrow();
		Instant gapStart = latest.getOccurredAt().isAfter(previous) ? latest.getOccurredAt() : previous;
		boolean gapPending = SessionTimeCalculator.hasConnectionGap(previous, receivedAt);
		int seq = latest.getSeq();
		Instant lastOccurred = latest.getOccurredAt();
		SessionState state = session.getCurrentState();
		Instant stateChangedAt = session.getStateChangedAt();

		for (Event input : pending) {
			Instant occurredAt = input.occurredAt().toInstant().truncatedTo(ChronoUnit.MICROS);
			validate(input, occurredAt, lastOccurred, receivedAt);
			if (gapPending && !occurredAt.isBefore(gapStart)) {
				gapPending = false;
				if (state != SessionState.PAUSED) {
					insertGap(sessionId, ++seq, gapStart, receivedAt);
					state = SessionState.PAUSED;
					stateChangedAt = gapStart;
				}
			}
			sessionEventDao.insert(SessionEvent.record(sessionId, input.eventId(), ++seq, input.type(),
					input.source(), input.reason(), occurredAt, receivedAt));
			lastOccurred = occurredAt;

			SessionState nextState = switch (input.type()) {
				case FOCUS -> SessionState.FOCUS;
				case PAUSE -> SessionState.PAUSED;
				case AWAY -> SessionState.AWAY;
				case UNKNOWN -> SessionState.UNKNOWN;
				default -> state;
			};
			if (nextState != state) {
				state = nextState;
				stateChangedAt = occurredAt;
			}
		}

		if (gapPending && state != SessionState.PAUSED) {
			insertGap(sessionId, seq + 1, gapStart, receivedAt);
			state = SessionState.PAUSED;
			stateChangedAt = gapStart;
		}
		focusSessionDao.updateEventState(sessionId, state, stateChangedAt, receivedAt);
		if (!pending.isEmpty() || gapPending) focusEvents.publishEvent(new FocusStateChanged(userId));
		return new Result(state, receivedAt);
	}

	private List<Event> distinctNewEvents(UUID sessionId, List<Event> events) {
		if (events.isEmpty()) {
			return List.of();
		}
		List<UUID> ids = events.stream().map(Event::eventId).distinct().toList();
		Set<UUID> seen = new HashSet<>(sessionEventDao.findExistingIds(sessionId, ids));
		List<Event> pending = new ArrayList<>();
		for (Event event : events) {
			if (seen.add(event.eventId())) {
				pending.add(event);
			}
		}
		return pending;
	}

	private void validate(Event event, Instant occurredAt, Instant lastOccurred, Instant now) {
		boolean reasonValid = switch (event.type()) {
			case UNKNOWN -> event.reason() != null && UNKNOWN_REASONS.contains(event.reason());
			case PAUSE -> event.reason() == null || PAUSE_REASONS.contains(event.reason());
			case START, END -> false;
			default -> event.reason() == null;
		};
		if (!reasonValid) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		}
		if (occurredAt.isBefore(lastOccurred) || event.occurredAt().toInstant().isAfter(now.plusSeconds(MAX_FUTURE_SECONDS))) {
			throw new BusinessException(ErrorCode.INVALID_EVENT_TIME);
		}
	}

	private void insertGap(UUID sessionId, int seq, Instant occurredAt, Instant receivedAt) {
		sessionEventDao.insert(SessionEvent.record(sessionId, UUID.randomUUID(), seq, EventType.PAUSE,
				EventSource.SYSTEM, EventReason.CONNECTION_GAP, occurredAt, receivedAt));
	}
}
