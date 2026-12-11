package com.wuxiamate.growth.service;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.focus.dao.FocusSessionDao;
import com.wuxiamate.focus.dto.FocusSession;
import com.wuxiamate.focus.enums.SessionStatus;
import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.persistence.UuidV7;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.growth.dao.SessionRewardDao;
import com.wuxiamate.growth.dao.UserGrowthDao;
import com.wuxiamate.growth.dto.SessionReward;
import com.wuxiamate.growth.dto.SessionReward.Status;
import com.wuxiamate.growth.dto.UserGrowth;
import com.wuxiamate.growth.dto.request.SessionRewardPreviewRequest;
import com.wuxiamate.growth.dto.response.SessionRewardPreviewResponse;
import com.wuxiamate.growth.dto.response.SessionRewardResponse;
import com.wuxiamate.growth.enums.Realm;
import com.wuxiamate.growth.service.SessionRewardPolicy.Decision;
import com.wuxiamate.growth.service.SessionRewardPolicy.Progress;
import com.wuxiamate.user.dao.UserDao;

import lombok.RequiredArgsConstructor;

/** 출관 보상 미리보기·정산·조회 */
@Service
@RequiredArgsConstructor
public class SessionRewardService {
	private final UserDao userDao;
	private final FocusSessionDao focusSessionDao;
	private final SessionRewardDao rewardDao;
	private final UserGrowthDao growthDao;
	private final AppTime appTime;

	// ------------------------------------------------------------
	// 1. 출관 보상 미리보기
	// ------------------------------------------------------------

	/** 1. 수련 유형에 필요한 결과값이 없으면 400 VALIDATION_FAILED
	 *  2. 요청으로 받은 결과와 성장 상태로 지급량·상승 경지를 계산. 내공 범위 초과 시 400 VALIDATION_FAILED
	 *  3. 수련·보상·내공 원장의 조회나 저장 없이 계산 결과 반환
	 */
	public SessionRewardPreviewResponse preview(SessionRewardPreviewRequest request) {
		if (!SessionRewardPolicy.hasRequiredMetrics(
				request.kind(), request.focusSeconds(), request.targetSeconds(), request.focusRate())) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		}
		Decision decision = SessionRewardPolicy.calculate(
				request.kind(), request.focusSeconds(), request.targetSeconds(), request.focusRate());
		Progress progress;
		try {
			progress = SessionRewardPolicy.projectGrowth(request.currentInnerPower(), request.currentRealm(), decision.amount());
		} catch (ArithmeticException exception) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		}
		return new SessionRewardPreviewResponse(SessionRewardPolicy.RULE_VERSION, decision.amount(), decision.baseMinutes(),
				decision.multiplier(), decision.goalReached(), decision.penalized(), decision.reason(),
				progress.innerPower(), progress.realm(), progress.realm().displayName(), progress.promoted());
	}

	// ------------------------------------------------------------
	// 2. 출관 보상 정산
	// ------------------------------------------------------------

	/** 1. 사용자 → 소유 수련 순으로 잠금 조회. 수련이 없으면 404 SESSION_NOT_FOUND
	 *  2. 이전 판정이 있으면 저장된 보상과 상승 경지를 반환
	 *  3. 확정값으로 지급량을 계산. 미확정이면 409 SESSION_REWARD_NOT_READY
	 *  4. 양수 지급 시 잔액·경지를 갱신하고, 판정과 원장을 같은 트랜잭션에 저장
	 *  5. 수동·자동 출관 호출자는 트랜잭션 시작 시 사용자 행을 잠그고 결과 확정 직후 호출
	 */
	@Transactional
	public SessionRewardResponse settle(UUID userId, UUID sessionId) {
		userDao.findByIdForUpdate(userId)
				.orElseThrow(() -> new BusinessException(ErrorCode.SESSION_NOT_FOUND));
		FocusSession session = focusSessionDao.findByUserIdAndIdForUpdate(userId, sessionId)
				.orElseThrow(() -> new BusinessException(ErrorCode.SESSION_NOT_FOUND));
		var existing = rewardDao.find(userId, sessionId);
		if (existing.isPresent()) {
			return SessionRewardResponse.from(existing.get());
		}

		Decision decision = decideConfirmedResult(session);
		Instant now = appTime.now();
		Realm promotion = null;
		if (decision.amount() > 0) {
			promotion = applyGrowth(userId, decision.amount(), now);
		}
		SessionReward reward = new SessionReward(UuidV7.next(), sessionId, userId,
				decision.amount() > 0 ? Status.GRANTED : Status.NOT_ELIGIBLE, decision.amount(),
				decision.baseMinutes(), decision.multiplier(), decision.goalReached(), decision.penalized(),
				decision.reason(), promotion);
		rewardDao.insert(reward, session, SessionRewardPolicy.RULE_VERSION, now);
		if (reward.status() == Status.GRANTED) {
			rewardDao.insertLedger(UuidV7.next(), reward, session.getEndedAt());
		}
		return SessionRewardResponse.from(reward);
	}

	/** 1. 폐기된 수련은 미지급 판정
	 *  2. 종료 결과가 미확정이면 409 SESSION_REWARD_NOT_READY
	 *  3. 저장된 결과값을 보상 계산에 전달
	 */
	private Decision decideConfirmedResult(FocusSession session) {
		if (session.getStatus() == SessionStatus.DISCARDED) {
			return SessionRewardPolicy.discarded();
		}
		Integer focus = session.getFocusSeconds();
		Integer target = session.getTargetSeconds();
		Integer rate = session.getFocusRate();
		if (session.getStatus() != SessionStatus.ENDED || session.getEndedAt() == null
				|| !SessionRewardPolicy.hasRequiredMetrics(session.getKind(), focus, target, rate)) {
			throw new BusinessException(ErrorCode.SESSION_REWARD_NOT_READY);
		}
		return SessionRewardPolicy.calculate(session.getKind(), focus, target, rate);
	}

	/** 1. 잠근 사용자의 잔액을 조회하고 성장 행이 없는 기존 계정은 0부터 초기화
	 *  2. 지급액을 더해 상위 경지 도달 여부를 계산하고 잔액과 경지를 갱신
	 *  3. 버전 충돌 시 409 CONCURRENT_MODIFICATION으로 전체 롤백
	 *  4. 이번 지급으로 경지가 상승한 경우에만 새 경지를 반환
	 */
	private Realm applyGrowth(UUID userId, int amount, Instant now) {
		UserGrowth growth = growthDao.findById(userId).orElseGet(() -> {
			UserGrowth initial = UserGrowth.start(userId, now);
			growthDao.insert(initial);
			return initial;
		});
		Progress progress = SessionRewardPolicy.projectGrowth(growth.getInnerPower(), growth.getRealm(), amount);
		if (growthDao.updateProgress(userId, growth.getVersion(), progress.innerPower(), progress.realm(), now) != 1) {
			throw new BusinessException(ErrorCode.CONCURRENT_MODIFICATION);
		}
		return progress.promoted() ? progress.realm() : null;
	}

	// ------------------------------------------------------------
	// 3. 출관 보상 조회
	// ------------------------------------------------------------

	/** 1. 사용자 소유의 저장된 보상 반환. 타인 수련이나 미정산이면 404 SESSION_REWARD_NOT_FOUND */
	public SessionRewardResponse get(UUID userId, UUID sessionId) {
		return find(userId, sessionId).orElseThrow(() -> new BusinessException(ErrorCode.SESSION_REWARD_NOT_FOUND));
	}

	public Optional<SessionRewardResponse> find(UUID userId, UUID sessionId) {
		return rewardDao.find(userId, sessionId).map(SessionRewardResponse::from);
	}
}
