package com.wuxiamate.user.service;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.wuxiamate.calendar.dao.CalendarEventDao;
import com.wuxiamate.calendar.dao.CalendarEventSeriesDao;
import com.wuxiamate.exam.dao.ExamDao;
import com.wuxiamate.focus.dao.FocusSessionDao;
import com.wuxiamate.growth.dao.SessionRewardDao;
import com.wuxiamate.growth.dao.UserGrowthDao;
import com.wuxiamate.plan.dao.PlanDao;
import com.wuxiamate.plan.dao.PlanSeriesDao;
import com.wuxiamate.room.service.RoomAdministration;
import com.wuxiamate.subject.dao.SubjectDao;
import com.wuxiamate.user.dao.SocialAccountDao;
import com.wuxiamate.user.dao.UserDailyGoalDao;
import com.wuxiamate.user.dao.UserDao;
import com.wuxiamate.user.dao.UserSettingsDao;
import com.wuxiamate.user.dao.UserTermsAgreementDao;
import com.wuxiamate.user.dto.User;

import lombok.RequiredArgsConstructor;

/**
 * 계정 영구 삭제 (하드 삭제)
 * - 사용처: 탈퇴 계정 복구 화면의 '새로 시작', 탈퇴 30일 지난 계정
 * - 외래 키가 RESTRICT라 하위 테이블부터 지우고 users를 마지막에 지움
 * - 새 도메인 테이블(과목·수련·계획 등)이 생기면 purge에 삭제 순서대로 추가
 *   - 빠뜨리면 users 삭제 시 외래 키 위반으로 전체가 실패하고 롤백
 */
@Service
@RequiredArgsConstructor
public class AccountPurgeServiceImpl implements AccountPurgeService {

	private final UserTermsAgreementDao termsAgreementDao;
	private final UserDailyGoalDao dailyGoalDao;
	private final UserSettingsDao settingsDao;
	private final UserGrowthDao growthDao;
	private final SessionRewardDao rewardDao;
	private final FocusSessionDao focusSessionDao;
	private final PlanDao planDao;
	private final PlanSeriesDao planSeriesDao;
	private final CalendarEventDao calendarEventDao;
	private final CalendarEventSeriesDao calendarEventSeriesDao;
	private final ExamDao examDao;
	private final SubjectDao subjectDao;
	private final SocialAccountDao socialAccountDao;
	private final UserDao userDao;
	private final RoomAdministration roomAdministration;
	private final AccountLifecycleTransaction transactions;

	/**
	 * 사용자와 모든 하위 기록을 한 트랜잭션으로 삭제
	 * 1. 사용자 행을 잠가 계정별 쓰기 작업과 삭제를 직렬화
	 * 2. 약관 동의 이력, 하루 목표 이력, 설정, 내공 원장, 보상 판정, 성장
	 * 3. 계획의 밀린 수련 참조 해제 후 수련 세션, 계획, 반복 규칙 삭제
	 * 4. 달력 일정과 반복 규칙
	 * 5. 시험과 시험·과목 연결, 과목과 소셜 계정 연결
	 * 6. 사용자
	 */
	@Override
	public void purge(UUID userId) {
		transactions.run(() -> {
			if (userDao.findByIdForUpdate(userId).isPresent()) deleteLocked(userId);
			return null;
		});
	}

	@Override
	public boolean purgeWithdrawn(UUID userId, Instant withdrawnAt) {
		return transactions.run(() -> {
			var current = userDao.findByIdForUpdate(userId);
			if (current.isEmpty() || current.get().getStatus() != User.Status.WITHDRAWN
					|| !Objects.equals(current.get().getWithdrawnAt(), withdrawnAt)) {
				return false;
			}
			deleteLocked(userId);
			return true;
		});
	}

	/**
	 * 1. 수련 세션과 계획의 상호 참조를 해제하고 수련, 계획, 반복 규칙 순서로 삭제
	 * 2. 남은 하위 데이터와 사용자를 외래 키 순서대로 삭제
	 */
	private void deleteLocked(UUID userId) {
		userDao.deleteLoginSessions(userId);
		termsAgreementDao.deleteAllOfUser(userId);
		dailyGoalDao.deleteAllOfUser(userId);
		settingsDao.deleteAllOfUser(userId);
		rewardDao.deleteLedgerOfUser(userId);
		rewardDao.deleteRewardsOfUser(userId);
		growthDao.deleteAllOfUser(userId);
		planDao.clearPushedReferences(userId);
		focusSessionDao.deleteAllOfUser(userId);
		planDao.deleteAllOfUser(userId);
		planSeriesDao.deleteAllOfUser(userId);
		calendarEventDao.deleteAllOfUser(userId);
		calendarEventSeriesDao.deleteAllOfUser(userId);
		examDao.deleteAllOfUser(userId);
		subjectDao.deleteAllOfUser(userId);
		socialAccountDao.deleteAllOfUser(userId);
		roomAdministration.purgeAccountHistory(userId);
		userDao.deleteById(userId);
	}
}
