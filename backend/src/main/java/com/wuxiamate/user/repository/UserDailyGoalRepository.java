package com.wuxiamate.user.repository;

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

	/** 사용자의 목표 이력 전체, 적용일 순 */
	List<UserDailyGoal> findAllByUserIdOrderByEffectiveFromAsc(UUID userId);

	/** 계정 정리용 일괄 삭제, 지운 행 수 반환 */
	@Modifying
	@Query("delete from UserDailyGoal g where g.userId = :userId")
	int deleteAllOfUser(@Param("userId") UUID userId);
}
