package com.wuxiamate.plan.dao;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.wuxiamate.plan.dto.Plan;
import com.wuxiamate.plan.dto.PlanWrite;

/** 날짜별 계획의 조회와 변경 */
@Mapper
public interface PlanDao {

	/** 1. 사용자 소유의 삭제되지 않은 계획 한 건 조회 */
	Optional<Plan> findVisible(@Param("userId") UUID userId, @Param("id") UUID id);

	/** 1. 조회 구간과 겹치는 사용자 계획을 시작 시각순으로 조회 */
	List<Plan> findRange(@Param("userId") UUID userId, @Param("from") Instant from, @Param("to") Instant to);

	Optional<Plan> findNextUntrained(@Param("userId") UUID userId, @Param("after") Instant after);

	List<Plan> findEndingAfter(@Param("userId") UUID userId, @Param("from") Instant from);

	int shiftAfterTraining(@Param("userId") UUID userId, @Param("id") UUID id,
			@Param("startsAt") Instant startsAt, @Param("endsAt") Instant endsAt,
			@Param("sessionId") UUID sessionId, @Param("now") Instant now);

	/** 1. 반복 수정 범위의 원래 날짜별 계획 조회 (숨긴 행 포함) */
	List<Plan> findOccurrences(@Param("userId") UUID userId, @Param("seriesId") UUID seriesId,
			@Param("from") LocalDate from);

	/** 1. 일반 계획 또는 반복 전개 행 목록 저장 */
	void insertAll(@Param("userId") UUID userId, @Param("plans") List<PlanWrite> plans, @Param("now") Instant now);

	/** 1. 기존 행의 시간·표시 정보 갱신 및 버전 증가 */
	int update(@Param("userId") UUID userId, @Param("plan") PlanWrite plan, @Param("version") int version,
			@Param("detached") boolean detached, @Param("now") Instant now);

	/** 1. 조회 버전이 맞는 사용자 계획의 삭제 시각 기록 */
	int hide(@Param("userId") UUID userId, @Param("id") UUID id, @Param("version") int version,
			@Param("detached") boolean detached, @Param("now") Instant now);

	/** 1. 계정 정리 전에 계획이 밀린 원인 수련 참조 해제 */
	void clearPushedReferences(@Param("userId") UUID userId);

	/** 1. 계정 정리 시 소유 계획 행 제거 */
	void deleteAllOfUser(@Param("userId") UUID userId);
}
