package com.wuxiamate.focus.service;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.focus.dao.FocusSessionDao;
import com.wuxiamate.focus.enums.SessionStatus;
import com.wuxiamate.growth.service.SessionRewardService;
import com.wuxiamate.user.dao.UserDao;

import lombok.RequiredArgsConstructor;

/** 끝난 수련의 순공을 원본 이벤트에서 다시 계산하는 서비스 */
@Service
@RequiredArgsConstructor
public class SessionRecalculationService {
	private static final String CAUSE = "순공 재계산";

	private final UserDao userDao;
	private final FocusSessionDao focusSessionDao;
	private final SessionResultService sessionResultService;
	private final SessionRewardService sessionRewardService;

	/**
	 * 수련 한 건 재계산
	 * 1. 사용자 → 소유 수련 순으로 잠금 조회, 없거나 정상 종료된 수련이 아니면 변경 없음
	 * 2. 원본 이벤트로 구간과 상태별 시간을 다시 만들고 현재 계산 버전 저장 (종료 시각·계획 이동은 유지)
	 * 3. 바뀐 결과로 보상 재판정, 차액이 있으면 원장에 기록
	 * 4. 하나라도 실패하면 수련·보상·잔액 모두 이전 상태 유지
	 */
	@Transactional
	public void recalculate(UUID userId, UUID sessionId) {
		if (userDao.findByIdForUpdate(userId).isEmpty()) {
			return;
		}
		var session = focusSessionDao.findOwnedForUpdate(userId, sessionId);
		if (session.isEmpty() || session.get().getStatus() != SessionStatus.ENDED) {
			return;
		}
		sessionResultService.saveResult(sessionId, session.get().getEndedAt());
		sessionRewardService.rejudge(userId, sessionId, CAUSE);
	}
}
