package com.wuxiamate.growth.dao;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.wuxiamate.focus.dto.FocusSession;
import com.wuxiamate.growth.dto.SessionReward;

@Mapper
public interface SessionRewardDao {
	/** 1. 사용자와 수련 ID가 모두 일치하는 판정을 조회 */
	Optional<SessionReward> find(@Param("userId") UUID userId, @Param("sessionId") UUID sessionId);

	/** 1. 수련별 판정과 판정 근거를 저장 */
	int insert(@Param("reward") SessionReward reward, @Param("session") FocusSession session,
			@Param("ruleVersion") String ruleVersion, @Param("now") Instant now);

	/** 1. 수련 종료 시각 기준으로 최초 지급을 원장에 추가 */
	int insertLedger(@Param("id") UUID id, @Param("reward") SessionReward reward, @Param("endedAt") Instant endedAt);

	int deleteLedgerOfUser(@Param("userId") UUID userId);

	int deleteRewardsOfUser(@Param("userId") UUID userId);
}
