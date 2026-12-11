package com.wuxiamate.growth.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.focus.dao.FocusSessionDao;
import com.wuxiamate.focus.dto.FocusSession;
import com.wuxiamate.focus.enums.SessionKind;
import com.wuxiamate.focus.enums.SessionStatus;
import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.persistence.UuidV7;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.growth.dao.SessionRewardDao;
import com.wuxiamate.growth.dao.UserGrowthDao;
import com.wuxiamate.growth.dto.SessionReward;
import com.wuxiamate.growth.dto.SessionReward.Reason;
import com.wuxiamate.growth.dto.SessionReward.Status;
import com.wuxiamate.growth.dto.UserGrowth;
import com.wuxiamate.growth.dto.response.SessionRewardResponse;
import com.wuxiamate.growth.enums.Realm;
import com.wuxiamate.user.dao.UserDao;

import lombok.RequiredArgsConstructor;

/** 확정된 출관 결과의 내공 지급과 경지 상승 */
@Service
@RequiredArgsConstructor
public class SessionRewardService {
	private static final String RULE_VERSION = "v1";
	private static final BigDecimal STANDARD_MULTIPLIER = new BigDecimal("1.00");
	private static final BigDecimal GOAL_MULTIPLIER = new BigDecimal("1.20");
	private static final BigDecimal PENALTY_MULTIPLIER = new BigDecimal("0.50");
	private static final int MIN_FOCUS_RATE = 70;

	private final UserDao userDao;
	private final FocusSessionDao focusSessionDao;
	private final SessionRewardDao rewardDao;
	private final UserGrowthDao growthDao;
	private final AppTime appTime;

	// ------------------------------------------------------------
	// 1. 출관 보상 정산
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

		Decision decision = decide(session);
		Instant now = appTime.now();
		Realm promotion = null;
		if (decision.amount() > 0) {
			promotion = applyGrowth(userId, decision.amount(), now);
		}
		SessionReward reward = new SessionReward(UuidV7.next(), sessionId, userId,
				decision.amount() > 0 ? Status.GRANTED : Status.NOT_ELIGIBLE, decision.amount(),
				decision.baseMinutes(), decision.multiplier(), decision.goalReached(), decision.penalized(),
				decision.reason(), promotion);
		rewardDao.insert(reward, session, RULE_VERSION, now);
		if (reward.status() == Status.GRANTED) {
			rewardDao.insertLedger(UuidV7.next(), reward, session.getEndedAt());
		}
		return SessionRewardResponse.from(reward);
	}

	/** 1. 폐기된 수련은 미지급 판정
	 *  2. 종료 결과가 미확정이면 409 SESSION_REWARD_NOT_READY, 순공 1분 미만이면 미지급
	 *  3. 폐관은 집중률 패널티, 목표 달성 보너스 순으로 배율 결정. 운기는 기본 배율 적용
	 *  4. 배율 적용 후 소수점 버림. 0이면 절사에 따른 미지급 판정
	 */
	private Decision decide(FocusSession session) {
		if (session.getStatus() == SessionStatus.DISCARDED) {
			return new Decision(0, 0, STANDARD_MULTIPLIER, false, false, Reason.SESSION_DISCARDED);
		}
		Integer focus = session.getFocusSeconds();
		if (session.getStatus() != SessionStatus.ENDED || session.getEndedAt() == null || focus == null || focus < 0) {
			throw new BusinessException(ErrorCode.SESSION_REWARD_NOT_READY);
		}
		int minutes = focus / 60;
		if (minutes == 0) {
			return new Decision(0, 0, STANDARD_MULTIPLIER, false, false, Reason.BELOW_MIN_FOCUS);
		}

		boolean goalReached = false;
		boolean penalized = false;
		BigDecimal multiplier = STANDARD_MULTIPLIER;
		if (session.getKind() == SessionKind.SECLUSION) {
			Integer focusRate = session.getFocusRate();
			if (focusRate == null || focusRate < 0 || focusRate > 100) {
				throw new BusinessException(ErrorCode.SESSION_REWARD_NOT_READY);
			}
			goalReached = focus >= session.getTargetSeconds();
			penalized = focusRate < MIN_FOCUS_RATE;
			if (penalized) {
				multiplier = PENALTY_MULTIPLIER;
			} else if (goalReached) {
				multiplier = GOAL_MULTIPLIER;
			}
		}
		int amount = multiplier.multiply(BigDecimal.valueOf(minutes)).setScale(0, RoundingMode.DOWN).intValueExact();
		Reason reason = amount == 0 ? Reason.BELOW_MIN_REWARD : null;
		return new Decision(amount, minutes, multiplier, goalReached, penalized, reason);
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
		long innerPower = Math.addExact(growth.getInnerPower(), amount);
		Realm realm = growth.getRealm().promote(innerPower);
		if (growthDao.updateProgress(userId, growth.getVersion(), innerPower, realm, now) != 1) {
			throw new BusinessException(ErrorCode.CONCURRENT_MODIFICATION);
		}
		return realm == growth.getRealm() ? null : realm;
	}

	private record Decision(int amount, int baseMinutes, BigDecimal multiplier, boolean goalReached,
			boolean penalized, Reason reason) {
	}

	// ------------------------------------------------------------
	// 2. 출관 보상 조회
	// ------------------------------------------------------------

	/** 1. 사용자 소유의 저장된 보상 반환. 타인 수련이나 미정산이면 404 SESSION_REWARD_NOT_FOUND */
	public SessionRewardResponse get(UUID userId, UUID sessionId) {
		return find(userId, sessionId).orElseThrow(() -> new BusinessException(ErrorCode.SESSION_REWARD_NOT_FOUND));
	}

	public Optional<SessionRewardResponse> find(UUID userId, UUID sessionId) {
		return rewardDao.find(userId, sessionId).map(SessionRewardResponse::from);
	}
}
