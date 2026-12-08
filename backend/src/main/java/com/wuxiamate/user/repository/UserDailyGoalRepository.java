package com.wuxiamate.user.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.wuxiamate.user.entity.UserDailyGoal;

/**
 * user_daily_goals 테이블 접근
 */
public interface UserDailyGoalRepository extends JpaRepository<UserDailyGoal, UUID> {

	// ------------------------------------------------------------
	// 1. 목표 이력 조회 및 저장
	// ------------------------------------------------------------

	/**
	 * 사용자의 목표 이력 전체 조회
	 * 1. 사용자 ID와 일치하는 목표 이력 조회
	 * 2. 적용 시작일 오름차순으로 반환 (이력이 없으면 빈 목록)
	 */
	List<UserDailyGoal> findAllByUserIdOrderByEffectiveFromAsc(UUID userId);

	/**
	 * 사용자와 적용일 기준 목표 저장
	 * 1. 해당 날짜에 이력이 없으면 새 행 추가
	 * 2. 유일 키가 충돌하면 해당 행의 목표 분과 수정 시각 갱신
	 */
	@Modifying
	@Query(value = """
			INSERT INTO user_daily_goals (user_id, effective_from, goal_minutes)
			VALUES (:userId, :day, :goalMinutes)
			ON CONFLICT (user_id, effective_from)
			DO UPDATE SET goal_minutes = EXCLUDED.goal_minutes, updated_at = now()
			""", nativeQuery = true)
	void upsert(@Param("userId") UUID userId, @Param("day") LocalDate day, @Param("goalMinutes") short goalMinutes);

	// ------------------------------------------------------------
	// 2. 계정 정리
	// ------------------------------------------------------------

	/**
	 * 사용자 목표 이력 일괄 삭제
	 * 1. 사용자 ID와 일치하는 모든 이력 삭제
	 * 2. 삭제된 행 수 반환
	 */
	@Modifying
	@Query("delete from UserDailyGoal g where g.userId = :userId")
	int deleteAllOfUser(@Param("userId") UUID userId);
}
