package com.wuxiamate.user.service;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.exam.dao.ExamDao;
import com.wuxiamate.focus.dao.FocusSessionDao;
import com.wuxiamate.growth.dao.UserGrowthDao;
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
	private final FocusSessionDao focusSessionDao;
	private final ExamDao examDao;
	private final SubjectDao subjectDao;
	private final SocialAccountDao socialAccountDao;
	private final UserDao userDao;

	/**
	 * 사용자와 모든 하위 기록을 한 트랜잭션으로 삭제
	 * 1. 사용자 행을 잠가 계정별 쓰기 작업과 삭제를 직렬화
	 * 2. 약관 동의 이력, 하루 목표 이력, 설정, 성장
	 * 3. 수련 세션 (수련 일지와 구간은 외래 키로 함께 삭제)
	 * 4. 시험과 시험·과목 연결, 과목과 소셜 계정 연결
	 * 5. 사용자
	 */
	@Transactional
	@Override
	public void purge(UUID userId) {
		if (userDao.findByIdForUpdate(userId).isEmpty()) {
			return;
		}
		deleteLocked(userId);
	}

	@Transactional
	@Override
	public boolean purgeWithdrawn(UUID userId, Instant withdrawnAt) {
		var current = userDao.findByIdForUpdate(userId);
		if (current.isEmpty() || current.get().getStatus() != User.Status.WITHDRAWN
				|| !Objects.equals(current.get().getWithdrawnAt(), withdrawnAt)) {
			return false;
		}
		deleteLocked(userId);
		return true;
	}

	/**
	 * 1. 수련 세션을 삭제한 뒤 시험을 삭제하고 시험·과목 연결을 함께 정리
	 * 2. 남은 하위 데이터와 사용자를 외래 키 순서대로 삭제
	 */
	private void deleteLocked(UUID userId) {
		termsAgreementDao.deleteAllOfUser(userId);
		dailyGoalDao.deleteAllOfUser(userId);
		settingsDao.deleteAllOfUser(userId);
		growthDao.deleteAllOfUser(userId);
		focusSessionDao.deleteAllOfUser(userId);
		examDao.deleteAllOfUser(userId);
		subjectDao.deleteAllOfUser(userId);
		socialAccountDao.deleteAllOfUser(userId);
		userDao.deleteById(userId);
	}
}
