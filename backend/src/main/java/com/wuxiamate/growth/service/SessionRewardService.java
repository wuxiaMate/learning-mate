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
import com.wuxiamate.growth.dto.SessionReward;
import com.wuxiamate.growth.dto.SessionReward.Status;
import com.wuxiamate.growth.dto.request.SessionRewardPreviewRequest;
import com.wuxiamate.growth.dto.response.SessionRewardPreviewResponse;
import com.wuxiamate.growth.dto.response.SessionRewardResponse;
import com.wuxiamate.growth.dto.response.SessionRewardResponse.Event;
import com.wuxiamate.growth.enums.Realm;
import com.wuxiamate.growth.enums.SolarTerm;
import com.wuxiamate.growth.service.SessionRewardPolicy.Decision;
import com.wuxiamate.growth.service.SessionRewardPolicy.Progress;
import com.wuxiamate.user.dao.UserDao;

import lombok.RequiredArgsConstructor;

/** 출관 보상 미리보기·정산·조회 */
@Service
@RequiredArgsConstructor
public class SessionRewardService {
	public static final String RULE_VERSION = SessionRewardPolicy.RULE_VERSION;

	private final UserDao userDao;
	private final FocusSessionDao focusSessionDao;
	private final SessionRewardDao rewardDao;
	private final GrowthService growthService;
	private final SolarTermService solarTermService;
	private final AppTime appTime;

	// ------------------------------------------------------------
	// 1. 출관 보상 미리보기
	// ------------------------------------------------------------

	/** 1. 수련 유형에 필요한 결과값이 없으면 400 VALIDATION_FAILED
	 *  2. 요청으로 받은 결과와 성장 상태로 지급량·상승 경지를 계산. 내공 범위 초과 시 400 VALIDATION_FAILED
	 *  3. 오늘 끝난 수련으로 보고 오늘이 절기면 절기 배율 포함
	 *  4. 수련·보상·내공 원장의 조회나 저장 없이 계산 결과 반환
	 */
	public SessionRewardPreviewResponse preview(SessionRewardPreviewRequest request) {
		if (!SessionRewardPolicy.hasRequiredMetrics(
				request.kind(), request.focusSeconds(), request.targetSeconds(), request.focusRate())) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		}
		Decision decision = SessionRewardPolicy.calculate(
				request.kind(), request.focusSeconds(), request.targetSeconds(), request.focusRate(),
				solarTermService.on(appTime.today()).orElse(null));
		Progress progress;
		try {
			progress = SessionRewardPolicy.projectGrowth(request.currentInnerPower(), request.currentRealm(), decision.amount());
		} catch (ArithmeticException exception) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		}
		return new SessionRewardPreviewResponse(SessionRewardPolicy.RULE_VERSION, decision.amount(), decision.baseMinutes(),
				decision.multiplier(), decision.goalReached(), decision.penalized(),
				Event.of(decision.event(), decision.eventMultiplier()), decision.reason(),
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
			promotion = growthService.applyGrowth(userId, decision.amount(), now);
		}
		SessionReward reward = reward(UuidV7.next(), session, decision, promotion);
		rewardDao.insert(reward, session, SessionRewardPolicy.RULE_VERSION, now);
		if (reward.status() == Status.GRANTED) {
			rewardDao.insertLedger(UuidV7.next(), reward, session.getEndedAt());
		}
		return SessionRewardResponse.from(reward);
	}

	/** 1. 폐기된 수련은 미지급 판정
	 *  2. 종료 결과가 미확정이면 409 SESSION_REWARD_NOT_READY
	 *  3. 저장된 결과값과 수련이 끝난 한국 날짜의 절기를 보상 계산에 전달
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
		SolarTerm term = solarTermService.on(appTime.dateAt(session.getEndedAt())).orElse(null);
		return SessionRewardPolicy.calculate(session.getKind(), focus, target, rate, term);
	}

	private static SessionReward reward(UUID id, FocusSession session, Decision decision, Realm promotion) {
		return new SessionReward(id, session.getId(), session.getUserId(),
				decision.amount() > 0 ? Status.GRANTED : Status.NOT_ELIGIBLE, decision.amount(),
				decision.baseMinutes(), decision.multiplier(), decision.goalReached(), decision.penalized(),
				decision.event(), decision.eventMultiplier(), decision.reason(), promotion);
	}

	// ------------------------------------------------------------
	// 3. 출관 보상 재판정
	// ------------------------------------------------------------

	/** 1. 사용자 → 소유 수련 순으로 잠금 조회. 수련이나 이전 판정이 없으면 변경 없이 false
	 *  2. 저장된 수련 결과를 현재 규칙으로 다시 계산
	 *  3. 이전 판정과 지급량이 다르면 차액을 잔액과 REWARD_ADJUST 원장에 반영 (줄어도 경지 유지)
	 *  4. 판정 행을 새 결과와 규칙 버전으로 갱신. 미지급으로 바뀌면 상승 경지 기록 제거
	 *  5. 지급량이 바뀐 경우에만 true
	 */
	@Transactional
	public boolean rejudge(UUID userId, UUID sessionId, String cause) {
		if (userDao.findByIdForUpdate(userId).isEmpty()) {
			return false;
		}
		var session = focusSessionDao.findByUserIdAndIdForUpdate(userId, sessionId);
		var previous = rewardDao.find(userId, sessionId);
		if (session.isEmpty() || previous.isEmpty()) {
			return false;
		}
		Decision decision = decideConfirmedResult(session.get());
		Instant now = appTime.now();
		int difference = decision.amount() - previous.get().amount();
		SessionReward next = reward(previous.get().id(), session.get(), decision,
				decision.amount() > 0 ? previous.get().promotedToRealm() : null);
		if (difference != 0) {
			growthService.applyGrowth(userId, difference, now);
			rewardDao.insertAdjustment(UuidV7.next(), next, difference, cause, now);
		}
		rewardDao.update(next, session.get(), SessionRewardPolicy.RULE_VERSION, now);
		return difference != 0;
	}

	// ------------------------------------------------------------
	// 4. 출관 보상 조회
	// ------------------------------------------------------------

	/** 1. 사용자 소유의 저장된 보상 반환. 타인 수련이나 미정산이면 404 SESSION_REWARD_NOT_FOUND */
	public SessionRewardResponse get(UUID userId, UUID sessionId) {
		return find(userId, sessionId).orElseThrow(() -> new BusinessException(ErrorCode.SESSION_REWARD_NOT_FOUND));
	}

	public Optional<SessionRewardResponse> find(UUID userId, UUID sessionId) {
		return rewardDao.find(userId, sessionId).map(SessionRewardResponse::from);
	}
}
