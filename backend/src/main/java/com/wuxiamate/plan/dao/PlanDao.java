package com.wuxiamate.plan.dao;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.wuxiamate.plan.dto.Plan;
import com.wuxiamate.plan.dto.PlanWrite;

/** 학습 에이전트가 저장한 계획의 조회와 등록 */
@Mapper
public interface PlanDao {

	/** 1. 사용자 소유의 삭제되지 않은 계획 한 건 조회 */
	Optional<Plan> findVisible(@Param("userId") UUID userId, @Param("id") UUID id);

	/** 1. 조회 구간과 겹치는 사용자 계획을 시작 시각순으로 조회 */
	List<Plan> findRange(@Param("userId") UUID userId, @Param("from") Instant from, @Param("to") Instant to);

	/** 1. 계획 한 건 저장 */
	void insert(@Param("userId") UUID userId, @Param("plan") PlanWrite plan, @Param("now") Instant now);

	/** 1. 계정 정리 전에 계획이 밀린 원인 수련 참조 해제 */
	void clearPushedReferences(@Param("userId") UUID userId);

	/** 1. 계정 정리 시 소유 계획 행 제거 */
	void deleteAllOfUser(@Param("userId") UUID userId);
}
