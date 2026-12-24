package com.wuxiamate.plan.service;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.wuxiamate.plan.dto.request.PlanSaveRequest;
import com.wuxiamate.plan.dto.request.PlanSeriesSaveRequest;
import com.wuxiamate.plan.dto.response.PlanResponse;
import com.wuxiamate.plan.dto.response.PlanScheduleResponse;
import com.wuxiamate.plan.dto.response.PlanSeriesDeleteResponse;
import com.wuxiamate.plan.dto.response.PlanSeriesResponse;
import com.wuxiamate.plan.dto.response.PlanSeriesSaveResponse;

/** 로그인 사용자의 일반·반복 계획 관리 */
public interface PlanService {

	/** 1. 시작일과 종료일에 걸친 소유 계획 조회 */
	List<PlanResponse> list(UUID userId, LocalDate from, LocalDate to);

	/** 1. 날짜 범위의 계획과 함께 순공·진행 상태·계획 없는 수련 조회 */
	PlanScheduleResponse schedule(UUID userId, LocalDate from, LocalDate to);

	/** 1. 편집할 소유 계획 한 건 조회 */
	PlanResponse get(UUID userId, UUID id);

	PlanResponse next(UUID userId, Instant after);

	/** 1. 일정 겹침 검사 후 일반 계획 등록 */
	PlanResponse create(UUID userId, PlanSaveRequest body);

	/** 1. 버전과 일정 확인 후 계획 한 건 수정 또는 반복에서 분리 */
	PlanResponse update(UUID userId, UUID id, PlanSaveRequest body);

	/** 1. 소유 계획 또는 반복의 한 날짜 숨김 삭제 */
	void delete(UUID userId, UUID id, int version);

	/** 1. 편집할 반복 규칙과 버전 조회 */
	PlanSeriesResponse getSeries(UUID userId, UUID id);

	/** 1. 반복 규칙과 생성 가능한 날짜별 계획을 한 트랜잭션으로 등록 */
	PlanSeriesSaveResponse createSeries(UUID userId, PlanSeriesSaveRequest body);

	/** 1. 반복 규칙 변경 후 내일 이후의 바꿀 수 있는 날짜만 갱신 */
	PlanSeriesSaveResponse updateSeries(UUID userId, UUID id, PlanSeriesSaveRequest body);

	/** 1. 선택한 회차 뒤의 보존 대상이 아닌 반복 계획을 숨김 */
	PlanSeriesDeleteResponse deleteSeries(UUID userId, UUID id, UUID afterPlanId, int version);
}
