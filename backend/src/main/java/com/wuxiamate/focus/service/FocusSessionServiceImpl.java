package com.wuxiamate.focus.service;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.exam.dao.ExamDao;
import com.wuxiamate.focus.dao.FocusSessionDao;
import com.wuxiamate.focus.dao.SessionEventDao;
import com.wuxiamate.focus.dto.request.StartFocusSessionRequest;
import com.wuxiamate.focus.dto.FocusSession;
import com.wuxiamate.focus.dto.SessionEvent;
import com.wuxiamate.focus.enums.SessionKind;
import com.wuxiamate.focus.enums.SessionStatus;
import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ConstraintViolations;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.plan.dao.PlanDao;
import com.wuxiamate.plan.dto.Plan;
import com.wuxiamate.subject.dao.SubjectDao;
import com.wuxiamate.user.dao.UserDao;
import com.wuxiamate.user.dto.User;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class FocusSessionServiceImpl implements FocusSessionService {
	private static final long MAX_FUTURE_START_SECONDS = 60;

	private final UserDao userDao;
	private final FocusSessionDao focusSessionDao;
	private final SessionEventDao sessionEventDao;
	private final PlanDao planDao;
	private final SubjectDao subjectDao;
	private final ExamDao examDao;
	private final AppTime appTime;
	private final ApplicationEventPublisher focusEvents;
	private final SessionResultService sessionResultService;

	@Transactional(readOnly = true)
	@Override
	public Optional<ActiveResult> active(UUID userId, UUID clientDeviceId) {
		Optional<FocusSession> active = focusSessionDao.findActive(userId);
		if (active.isPresent() && !active.get().getClientDeviceId().equals(clientDeviceId.toString())) {
			throw new BusinessException(ErrorCode.SESSION_ON_OTHER_DEVICE,
					Map.of("sessionId", active.get().getId()));
		}
		return active.map(session -> {
			var result = sessionResultService.currentResult(session);
			return new ActiveResult(session, result.focusSeconds(), result.awaySeconds() + result.unknownSeconds());
		});
	}

	@Transactional(readOnly = true)
	@Override
	public FocusSession autoEnded(UUID userId, UUID sessionId) {
		return focusSessionDao.findAutoEnded(userId, sessionId)
				.orElseThrow(() -> new BusinessException(ErrorCode.SESSION_NOT_FOUND));
	}

	/** 1. 사용자 잠금 후 입관 재시도·진행 중 세션 확인
	 *  2. 입력과 계획 소유권 검증 (400 VALIDATION_FAILED, 404 PLAN_NOT_FOUND)
	 *  3. 사용자별 회차를 배정하고 세션과 시작 이벤트 저장
	 */
	@Transactional
	@Override
	public StartResult start(UUID userId, StartFocusSessionRequest request) {
		// 같은 사용자의 동시 요청이 회차를 배정하고 세션을 만드는 구간을 직렬화한다.
		User user = userDao.findByIdForUpdate(userId).orElse(null);
		if (user == null || user.getStatus() != User.Status.ACTIVE) {
			throw new BusinessException(ErrorCode.UNAUTHENTICATED);
		}

		FocusSession existing = focusSessionDao.findByUserIdAndClientKey(userId, request.clientKey())
				.orElse(null);
		if (existing != null) {
			if (!existing.getClientDeviceId().equals(request.clientDeviceId().toString())) {
				throw new BusinessException(ErrorCode.SESSION_ALREADY_ACTIVE);
			}
			return new StartResult(existing, false);
		}
		if (focusSessionDao.existsByUserIdAndStatus(userId, SessionStatus.ACTIVE)) {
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
		UUID planId = request.planId();
		Plan plan = planId == null ? null : planDao.findVisible(userId, planId)
				.orElseThrow(() -> new BusinessException(ErrorCode.PLAN_NOT_FOUND));
		UUID subjectId = request.subjectId();
		UUID examId = request.examId();
		if (subjectId != null && subjectDao.findByIdAndUserId(subjectId, userId).isEmpty()) {
			throw new BusinessException(ErrorCode.SUBJECT_NOT_FOUND);
		}
		if (examId != null && (plan == null || !examId.equals(plan.examId()))
				&& !examDao.existsUpcoming(examId, userId, appTime.dateAt(now))) {
			throw new BusinessException(ErrorCode.EXAM_NOT_FOUND);
		}

		int roundNo = focusSessionDao.findLatestRoundNo(userId) + 1;
		FocusSession session = FocusSession.start(
				user, roundNo, request.clientKey(), request.kind(), request.title(), request.targetSeconds(),
				request.placeCode(), request.clientDeviceId(), request.clientPlatform(), request.clientAppVersion(),
				startedAt, now, planId, subjectId, examId);
		try {
			focusSessionDao.insert(session);
		} catch (DuplicateKeyException ex) {
			if ("uk_focus_sessions_one_active".equals(ConstraintViolations.nameOf(ex))) {
				throw new BusinessException(ErrorCode.SESSION_ALREADY_ACTIVE);
			}
			throw ex;
		}
		sessionEventDao.insert(SessionEvent.start(session));
		focusEvents.publishEvent(new FocusStateChanged(userId));
		return new StartResult(session, true);
	}
}
