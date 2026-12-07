package com.wuxiamate.growth.repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.wuxiamate.growth.entity.UserGrowth;

/**
 * user_growth 테이블 접근 (PK = user_id)
 */
public interface UserGrowthRepository extends JpaRepository<UserGrowth, UUID> {

	/** 계정 정리용 일괄 삭제, 지운 행 수 반환 */
	@Modifying
	@Query("delete from UserGrowth g where g.userId = :userId")
	int deleteAllOfUser(@Param("userId") UUID userId);
}
