package com.wuxiamate.plan.dao;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.wuxiamate.plan.dto.PlanTrainingSummary;
import com.wuxiamate.plan.dto.response.PlanScheduleResponse.UnplannedSession;

/** 주간 일정에서 함께 표시하는 수련 데이터 조회 */
@Mapper
public interface PlanScheduleDao {

	/** 1. 날짜 범위에 있는 소유 계획별 확정 순공과 활성 수련 여부 조회 */
	List<PlanTrainingSummary> summarizeTraining(@Param("userId") UUID userId, @Param("from") Instant from,
			@Param("to") Instant to);

	/** 1. 범위와 겹치는 종료 수련 중 표시 가능한 계획에 연결되지 않은 행 조회 */
	List<UnplannedSession> findUnplanned(@Param("userId") UUID userId, @Param("from") Instant from, @Param("to") Instant to);
}
