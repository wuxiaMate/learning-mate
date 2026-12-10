package com.wuxiamate.focus.dao;

import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.wuxiamate.focus.dto.FocusSession;
import com.wuxiamate.focus.enums.SessionStatus;

@Mapper
public interface FocusSessionDao {

	Optional<FocusSession> findById(@Param("sessionId") UUID sessionId);

	/** 1. 사용자 소유 수련을 잠금 조회하고 종료 계산 결과를 함께 반환 */
	Optional<FocusSession> findByUserIdAndIdForUpdate(@Param("userId") UUID userId, @Param("sessionId") UUID sessionId);

	Optional<FocusSession> findByUserIdAndClientKey(@Param("userId") UUID userId, @Param("clientKey") UUID clientKey);

	boolean existsByUserIdAndStatus(@Param("userId") UUID userId, @Param("status") SessionStatus status);

	int findLatestRoundNo(@Param("userId") UUID userId);

	int insert(FocusSession session);

	int deleteAllOfUser(@Param("userId") UUID userId);
}
