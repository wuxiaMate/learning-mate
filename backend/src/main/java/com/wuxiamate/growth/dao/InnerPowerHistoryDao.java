package com.wuxiamate.growth.dao;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.wuxiamate.focus.enums.SessionKind;
import com.wuxiamate.growth.dto.SessionReward;
import com.wuxiamate.growth.dto.response.InnerPowerHistory;
import com.wuxiamate.growth.enums.SolarTerm;

/** 내공 원장과 미지급 판정을 합쳐 읽는 조회 매퍼 */
@Mapper
public interface InnerPowerHistoryDao {

	/**
	 * 1. 원장 항목과, 원장이 없는 미지급 수련을 최신순으로 합쳐 조회 (폐기 수련 제외)
	 * 2. 기준 시각과 ID가 있으면 그보다 오래된 항목만 반환
	 */
	List<Row> find(@Param("userId") UUID userId, @Param("beforeAt") Instant beforeAt,
			@Param("beforeId") UUID beforeId, @Param("limit") int limit);

	record Row(UUID id, InnerPowerHistory.Type type, int amount, Instant occurredAt, String memo, UUID sessionId,
			SessionKind kind, String title, Integer baseMinutes, BigDecimal multiplier, boolean goalReached,
			boolean penalized, SolarTerm eventCode, BigDecimal eventMultiplier, SessionReward.Reason reasonCode,
			String questCode, String questVersion, boolean adjusted) {
	}
}
