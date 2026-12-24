package com.wuxiamate.plan.dao;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.wuxiamate.plan.dto.PlanSeries;

/** 반복 계획 규칙의 조회와 변경 */
@Mapper
public interface PlanSeriesDao {

	/** 1. 사용자에게 보이는 반복 규칙 조회 */
	Optional<PlanSeries> findVisible(@Param("userId") UUID userId, @Param("id") UUID id);

	/** 1. 반복 규칙과 기간 저장 */
	void insert(@Param("userId") UUID userId, @Param("series") PlanSeries series, @Param("now") Instant now);

	/** 1. 조회 버전과 소유자가 동일한 규칙 갱신 */
	int update(@Param("userId") UUID userId, @Param("series") PlanSeries series, @Param("now") Instant now);

	/** 1. 조회 버전과 소유자가 일치하는 반복 규칙을 종료 */
	int hide(@Param("userId") UUID userId, @Param("id") UUID id, @Param("version") int version,
			@Param("now") Instant now);

	/** 1. 계정 정리에서 날짜별 계획이 제거된 뒤 반복 규칙 제거 */
	void deleteAllOfUser(@Param("userId") UUID userId);
}
