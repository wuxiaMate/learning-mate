package com.wuxiamate.plan.controller;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.wuxiamate.global.annotation.LoginUser;
import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.response.ApiResponse;
import com.wuxiamate.plan.dto.request.PlanSaveRequest;
import com.wuxiamate.plan.dto.request.PlanSeriesSaveRequest;
import com.wuxiamate.plan.dto.response.PlanResponse;
import com.wuxiamate.plan.dto.response.PlanScheduleResponse;
import com.wuxiamate.plan.dto.response.PlanSeriesDeleteResponse;
import com.wuxiamate.plan.dto.response.PlanSeriesResponse;
import com.wuxiamate.plan.dto.response.PlanSeriesSaveResponse;
import com.wuxiamate.plan.service.PlanService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** 로그인 사용자의 일반·반복 계획 편집 API */
@RestController
@RequestMapping("/api/plans")
@RequiredArgsConstructor
public class PlanController {

	private final PlanService planService;

	@GetMapping("/next")
	public ApiResponse<PlanResponse> next(@LoginUser UUID userId,
			@RequestParam @DateTimeFormat(iso = ISO.DATE_TIME) Instant after) {
		return ApiResponse.ok(planService.next(userId, after));
	}

	// ------------------------------------------------------------
	// 1. 편집에 필요한 날짜별 계획과 일반 계획 변경
	// ------------------------------------------------------------

	/** 1. 한국 날짜 범위와 겹치는 내 계획 목록을 200으로 반환 */
	@GetMapping
	public ResponseEntity<ApiResponse<List<PlanResponse>>> list(@LoginUser UUID userId,
			@RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate from,
			@RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate to) {
		return ResponseEntity.ok()
				.cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(planService.list(userId, from, to)));
	}

	/** 1. 주간 계획과 실제 순공, 진행 상태, 계획 없는 종료 수련을 200으로 반환 */
	@GetMapping("/schedule")
	public ResponseEntity<ApiResponse<PlanScheduleResponse>> schedule(@LoginUser UUID userId,
			@RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate from,
			@RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate to) {
		return ResponseEntity.ok()
				.cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(planService.schedule(userId, from, to)));
	}

	/** 1. 상세 편집에 필요한 내 계획과 버전 반환 (대상 없음 404 PLAN_NOT_FOUND) */
	@GetMapping("/{id}")
	public ResponseEntity<ApiResponse<PlanResponse>> get(@LoginUser UUID userId, @PathVariable String id) {
		return ResponseEntity.ok()
				.cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(planService.get(userId, parseId(id))));
	}

	/** 1. 일반 계획 검증·저장 후 201 반환 (겹침 409 PLAN_OVERLAP) */
	@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<ApiResponse<PlanResponse>> create(@LoginUser UUID userId, @Valid @RequestBody PlanSaveRequest body) {
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(ApiResponse.ok(planService.create(userId, body)));
	}

	/** 1. 일반 계획 또는 반복의 하루를 수정해 200 반환 (버전 불일치 409 CONCURRENT_MODIFICATION) */
	@PutMapping(path = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ApiResponse<PlanResponse> update(@LoginUser UUID userId, @PathVariable String id,
			@Valid @RequestBody PlanSaveRequest body) {
		return ApiResponse.ok(planService.update(userId, parseId(id), body));
	}

	/** 1. 지정한 계획 한 건을 숨기고 204 반환 (보호 대상 반복 일자 409 PLAN_OCCURRENCE_PROTECTED) */
	@DeleteMapping("/{id}")
	public ResponseEntity<Void> delete(@LoginUser UUID userId, @PathVariable String id, @RequestParam int version) {
		planService.delete(userId, parseId(id), version);
		return ResponseEntity.noContent().build();
	}

	// ------------------------------------------------------------
	// 2. 반복 계획 규칙
	// ------------------------------------------------------------

	/** 1. 이후 모두 수정에 필요한 내 반복 규칙과 버전 반환 */
	@GetMapping("/series/{id}")
	public ResponseEntity<ApiResponse<PlanSeriesResponse>> getSeries(@LoginUser UUID userId, @PathVariable String id) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(planService.getSeries(userId, parseId(id))));
	}

	/** 1. 반복 규칙과 날짜별 계획을 저장한 뒤 규칙과 충돌 날짜를 201로 반환 */
	@PostMapping(path = "/series", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<ApiResponse<PlanSeriesSaveResponse>> createSeries(@LoginUser UUID userId,
			@Valid @RequestBody PlanSeriesSaveRequest body) {
		return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(planService.createSeries(userId, body)));
	}

	/** 1. 규칙을 바꾸고 내일 이후 날짜별 변경 결과를 200으로 반환 */
	@PutMapping(path = "/series/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ApiResponse<PlanSeriesSaveResponse> updateSeries(@LoginUser UUID userId, @PathVariable String id,
			@Valid @RequestBody PlanSeriesSaveRequest body) {
		return ApiResponse.ok(planService.updateSeries(userId, parseId(id), body));
	}

	/** 1. 선택한 회차 다음 날부터 반복을 종료하고 숨겨진 계획 ID를 반환 */
	@DeleteMapping("/series/{id}/after/{afterPlanId}")
	public ApiResponse<PlanSeriesDeleteResponse> deleteSeries(@LoginUser UUID userId, @PathVariable String id,
			@PathVariable String afterPlanId, @RequestParam int version) {
		return ApiResponse.ok(planService.deleteSeries(userId, parseId(id), parseId(afterPlanId), version));
	}

	/** 1. 경로에 들어온 표준 UUID 형식 검증 (오류 400 VALIDATION_FAILED) */
	private UUID parseId(String value) {
		try {
			UUID id = UUID.fromString(value);
			if (id.toString().equalsIgnoreCase(value)) return id;
		} catch (IllegalArgumentException exception) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		}
		throw new BusinessException(ErrorCode.VALIDATION_FAILED);
	}
}
