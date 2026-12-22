package com.wuxiamate.growth.dao;

import java.time.Instant;
import java.util.List;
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

	/** 1. 재판정 결과와 규칙 버전, 판정 근거로 기존 판정 행을 갱신 */
	int update(@Param("reward") SessionReward reward, @Param("session") FocusSession session,
			@Param("ruleVersion") String ruleVersion, @Param("now") Instant now);

	/** 1. 재판정 차액을 사유와 함께 재판정 시각으로 원장에 추가 */
	int insertAdjustment(@Param("id") UUID id, @Param("reward") SessionReward reward, @Param("amount") int amount,
			@Param("memo") String memo, @Param("now") Instant now);

	/** 1. 현재 규칙 버전과 다른 판정을 판정 ID 순으로 조회 */
	List<Target> findOutdated(@Param("ruleVersion") String ruleVersion, @Param("afterId") UUID afterId,
			@Param("limit") int limit);

	/** 1. 종료 시각이 시작 이상·종료 미만인 수련의 판정 조회 */
	List<Target> findEndedBetween(@Param("from") Instant from, @Param("to") Instant to);

	/** 재판정할 판정과 수련, 사용자 */
	record Target(UUID id, UUID sessionId, UUID userId) {
	}

	int deleteLedgerOfUser(@Param("userId") UUID userId);

	int deleteRewardsOfUser(@Param("userId") UUID userId);
}
