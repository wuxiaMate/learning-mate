package com.wuxiamate.user.service;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.user.dao.UserDailyGoalDao;
import com.wuxiamate.user.dto.response.DailyGoalResponse;
import com.wuxiamate.user.entity.UserDailyGoal;

import lombok.RequiredArgsConstructor;

/**
 * 로그인 사용자의 하루 순공 목표 관리
 * - 적용 시작일은 서비스 시간대의 오늘 날짜 기준
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DailyGoalServiceImpl implements DailyGoalService {

	private final AppTime appTime;
	private final UserDailyGoalDao dailyGoalDao;

	// ------------------------------------------------------------
	// 1. 목표 이력 조회 및 저장
	// ------------------------------------------------------------

	/**
	 * 사용자 목표 이력 조회
	 * 1. 사용자 ID로 적용 시작일 오름차순 이력 조회
	 * 2. 적용 시작일과 목표 분을 응답 목록으로 변환 (이력이 없으면 빈 목록)
	 */
	@Override
	public List<DailyGoalResponse> getHistory(UUID userId) {
		return dailyGoalDao.findAllByUserIdOrderByEffectiveFromAsc(userId).stream()
				.map(goal -> new DailyGoalResponse(goal.getEffectiveFrom(), goal.getGoalMinutes()))
				.toList();
	}

	/**
	 * 오늘 적용할 하루 목표 저장
	 * 1. 서비스 시간대 기준 오늘 날짜 계산
	 * 2. 오늘 이력이 없으면 추가, 있으면 목표 분과 수정 시각 갱신
	 * 3. 저장한 적용 시작일과 목표 분 반환
	 */
	@Transactional
	@Override
	public DailyGoalResponse saveToday(UUID userId, short goalMinutes) {
		LocalDate today = appTime.today();
		dailyGoalDao.upsert(UserDailyGoal.forDay(userId, today, goalMinutes, appTime.now()));
		return new DailyGoalResponse(today, goalMinutes);
	}
}
