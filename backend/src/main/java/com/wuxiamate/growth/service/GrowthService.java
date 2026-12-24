package com.wuxiamate.growth.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.growth.dao.UserGrowthDao;
import com.wuxiamate.growth.dto.UserGrowth;
import com.wuxiamate.growth.enums.Realm;
import com.wuxiamate.growth.enums.SolarTerm;
import com.wuxiamate.growth.service.SessionRewardPolicy.Progress;
import com.wuxiamate.statistics.service.FocusStatisticsService;
import com.wuxiamate.user.dao.UserDao;

import lombok.RequiredArgsConstructor;

/** 출관과 퀘스트가 공유하는 내공 잔액 및 경지 갱신, 회원이 고른 인물 외형 관리 */
@Service
@RequiredArgsConstructor
public class GrowthService {
	private final UserGrowthDao userGrowthDao;
	private final UserDao userDao;
	private final FocusStatisticsService focusStatisticsService;
	private final SolarTermService solarTermService;
	private final AppTime appTime;

	/**
	 * 회원의 성장 상태
	 * - 누적 내공과 경지·고른 외형(null이면 현재 경지 외형)·변경 버전 및 한국 날짜별 내공
	 * - joinedDays: 가입한 날을 1일째로 센 입문 일수
	 * - streakDays: 하루 목표를 채운 날이 이어진 수 (오늘 아직 못 채웠으면 어제까지)
	 * - solarTerm: 오늘이 절기면 절기 이름, 아니면 null
	 */
	public record Summary(long innerPower, Realm realm, Realm appearance, int version, LocalDate date, long todayPower,
			long joinedDays, int streakDays, String solarTerm) {}

	// ------------------------------------------------------------
	// 1. 한국 날짜 기준 잔액 조회
	// ------------------------------------------------------------

	/** 1. 서버 시각으로 현재 성장 조회 기준 확정 */
	@Transactional(readOnly = true)
	public Summary summary(UUID userId) {
		return summary(userId, appTime.now());
	}

	/**
	 * 1. 요청 시각의 한국 날짜를 UTC 범위로 변환해 해당 날짜 원장 합산
	 * 2. 성장 행이 없는 기존 회원은 삼류·잔액 0으로 표시
	 * 3. 입문 일수·연속 수련일·절기는 저장하지 않고 조회할 때 계산
	 */
	public Summary summary(UUID userId, Instant now) {
		var date = appTime.dateAt(now);
		var range = appTime.dayRange(date);
		long todayPower = userGrowthDao.sumLedger(userId, range.from(), range.to());
		var row = userGrowthDao.findById(userId).orElseGet(() -> UserGrowth.start(userId, now));
		long joinedDays = userDao.findById(userId)
				.map(user -> ChronoUnit.DAYS.between(appTime.dateAt(user.getCreatedAt()), date) + 1).orElse(1L);
		return new Summary(row.getInnerPower(), row.getRealm(), row.getAppearance(), row.getVersion(), date, todayPower,
				joinedDays, focusStatisticsService.streakDays(userId, date),
				solarTermService.on(date).map(SolarTerm::displayName).orElse(null));
	}

	// ------------------------------------------------------------
	// 2. 내공과 경지 갱신
	// ------------------------------------------------------------

	/** 1. 잠근 사용자의 잔액을 조회하고 성장 행이 없는 기존 계정은 0부터 초기화
	 *  2. 지급액(재판정 차액은 음수 가능)을 더해 상위 경지 도달 여부를 계산하고 잔액과 경지를 갱신
	 *  3. 버전 충돌 시 409 CONCURRENT_MODIFICATION으로 전체 롤백
	 *  4. 이번 지급으로 경지가 상승한 경우에만 새 경지를 반환
	 */
	@Transactional(propagation = Propagation.MANDATORY)
	public Realm applyGrowth(UUID userId, int amount, Instant now) {
		UserGrowth growth = userGrowthDao.findById(userId).orElseGet(() -> {
			UserGrowth initial = UserGrowth.start(userId, now);
			userGrowthDao.insert(initial);
			return initial;
		});
		Progress progress = SessionRewardPolicy.projectGrowth(growth.getInnerPower(), growth.getRealm(), amount);
		if (userGrowthDao.updateProgress(userId, growth.getVersion(), progress.innerPower(), progress.realm(), now) != 1) {
			throw new BusinessException(ErrorCode.CONCURRENT_MODIFICATION);
		}
		return progress.promoted() ? progress.realm() : null;
	}

	// ------------------------------------------------------------
	// 3. 인물 외형 변경
	// ------------------------------------------------------------

	/**
	 * 1. 회원의 현재 경지 조회, 성장 행이 없는 기존 회원은 삼류로 판정
	 * 2. 현재 경지보다 높은 경지의 외형이면 409 APPEARANCE_LOCKED
	 * 3. 현재 경지의 외형을 고르면 null로 저장해 다음 경지에 오를 때 외형도 함께 변경
	 * 4. 이전 경지의 외형을 고르면 경지가 올라도 고른 외형 유지
	 * 5. 변경된 성장 상태 반환
	 */
	@Transactional
	public Summary changeAppearance(UUID userId, Realm appearance) {
		var now = appTime.now();
		var realm = userGrowthDao.findById(userId).map(UserGrowth::getRealm).orElse(Realm.SAMRYU);
		if (appearance.compareTo(realm) > 0) {
			throw new BusinessException(ErrorCode.APPEARANCE_LOCKED);
		}
		userGrowthDao.updateAppearance(userId, appearance == realm ? null : appearance, now);
		return summary(userId, now);
	}
}
