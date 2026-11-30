package com.wuxiamate.focus.service;

import java.time.Instant;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.wuxiamate.focus.dto.request.StartFocusSessionRequest;
import com.wuxiamate.focus.entity.FocusSession;
import com.wuxiamate.focus.entity.SessionEvent;
import com.wuxiamate.focus.enums.SessionStatus;
import com.wuxiamate.focus.repository.FocusSessionRepository;
import com.wuxiamate.focus.repository.SessionEventRepository;
import com.wuxiamate.user.entity.User;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class FocusSessionService {
	private final EntityManager entityManager;
	private final FocusSessionRepository focusSessionRepository;
	private final SessionEventRepository sessionEventRepository;
	
	@Transactional
	public FocusSession start(Long userId, StartFocusSessionRequest request) {
		Instant startedAt = request.startedAt().toInstant();
		if (startedAt.isAfter(Instant.now().plusSeconds(60))) {
			throw new ResponseStatusException(
					HttpStatus.BAD_REQUEST, "VALIDATION_FAILED");
		}
		
		User user = entityManager.find(User.class, userId, LockModeType.PESSIMISTIC_WRITE);
		
		if (focusSessionRepository.existsByUser_IdAndStatus(userId, SessionStatus.ACTIVE)) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "SESSION_ALREADY_ACTIVE");
		}
		
		FocusSession session = focusSessionRepository.save(
				FocusSession.start(user, request.mode(), request.goal(), startedAt)
		);
		
		sessionEventRepository.save(SessionEvent.start(session));
		
		return session;
	}
}
