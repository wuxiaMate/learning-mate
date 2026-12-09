package com.wuxiamate.focus.service;

import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.focus.dto.request.StartFocusSessionRequest;
import com.wuxiamate.focus.entity.FocusSession;
import com.wuxiamate.focus.entity.SessionEvent;
import com.wuxiamate.focus.enums.SessionKind;
import com.wuxiamate.focus.enums.SessionStatus;
import com.wuxiamate.focus.repository.FocusSessionRepository;
import com.wuxiamate.focus.repository.SessionEventRepository;
import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.user.entity.User;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class FocusSessionService {
	private static final long MAX_FUTURE_START_SECONDS = 60;

	private final EntityManager entityManager;
	private final FocusSessionRepository focusSessionRepository;
	private final SessionEventRepository sessionEventRepository;
	private final AppTime appTime;

	public record StartResult(FocusSession session, boolean created) {
	}

	@Transactional
	public StartResult start(UUID userId, StartFocusSessionRequest request) {
		// 같은 사용자의 동시 요청이 회차를 배정하고 세션을 만드는 구간을 직렬화한다.
		User user = entityManager.find(User.class, userId, LockModeType.PESSIMISTIC_WRITE);
		if (user == null || user.getStatus() != User.Status.ACTIVE) {
			throw new BusinessException(ErrorCode.UNAUTHENTICATED);
		}

		FocusSession existing = focusSessionRepository.findByUser_IdAndClientKey(userId, request.clientKey())
				.orElse(null);
		if (existing != null) {
			if (!existing.getClientDeviceId().equals(request.clientDeviceId().toString())) {
				throw new BusinessException(ErrorCode.SESSION_ALREADY_ACTIVE);
			}
			return new StartResult(existing, false);
		}
		if (focusSessionRepository.existsByUser_IdAndStatus(userId, SessionStatus.ACTIVE)) {
			throw new BusinessException(ErrorCode.SESSION_ALREADY_ACTIVE);
		}

		Instant now = appTime.now();
		Instant startedAt = request.startedAt().toInstant();
		boolean seclusion = request.kind() == SessionKind.SECLUSION;
		if (startedAt.isAfter(now.plusSeconds(MAX_FUTURE_START_SECONDS))
				|| seclusion != (request.targetSeconds() != null)
				|| !request.placeCode().supports(request.kind())) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		}

		int roundNo = focusSessionRepository.findLatestRoundNo(userId) + 1;
		FocusSession session = focusSessionRepository.save(FocusSession.start(
				user, roundNo, request.clientKey(), request.kind(), request.title(), request.targetSeconds(),
				request.placeCode(), request.clientDeviceId(), startedAt, now));
		sessionEventRepository.save(SessionEvent.start(session));
		return new StartResult(session, true);
	}
}
