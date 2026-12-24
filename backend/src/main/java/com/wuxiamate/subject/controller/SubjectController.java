package com.wuxiamate.subject.controller;

import java.util.List;
import java.util.UUID;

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
import com.wuxiamate.global.response.ApiResponse;
import com.wuxiamate.subject.dto.request.SubjectCreateRequest;
import com.wuxiamate.subject.dto.request.SubjectNameRequest;
import com.wuxiamate.subject.dto.request.SubjectUpdateRequest;
import com.wuxiamate.subject.dto.response.SubjectResponse;
import com.wuxiamate.subject.service.SubjectService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** 로그인 사용자 과목 관리 API */
@RestController
@RequestMapping("/api/subjects")
@RequiredArgsConstructor
public class SubjectController {

	private final SubjectService subjectService;

	// ------------------------------------------------------------
	// 1. 과목 조회 및 선택
	// ------------------------------------------------------------

	/**
	 * GET /api/subjects: 내 과목 목록 조회
	 * 1. 세션으로 사용자 확인 (미로그인 401 UNAUTHENTICATED)
	 * 2. 검색어 길이 검증 (40자 초과 400 VALIDATION_FAILED)
	 * 3. 이름에 검색어를 포함하는 과목을 저장 순서대로 200 반환 (빈 검색어는 전체 목록)
	 */
	@GetMapping
	public ResponseEntity<ApiResponse<List<SubjectResponse>>> list(
			@LoginUser UUID userId,
			@RequestParam(name = "q", defaultValue = "") String query) {
		return ResponseEntity.ok()
				.cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(subjectService.list(userId, query)));
	}

	/**
	 * POST /resolve: 이름으로 과목 선택 또는 즉석 추가
	 * 1. 로그인 사용자와 입력 이름 검증 (미로그인 401, 입력 오류 400 VALIDATION_FAILED)
	 * 2. 해당 과목을 조회하거나 추가해 200 반환 (한도 도달 422 SUBJECT_LIMIT)
	 */
	@PostMapping(path = "/resolve", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ApiResponse<SubjectResponse> resolve(@LoginUser UUID userId, @Valid @RequestBody SubjectNameRequest body) {
		return ApiResponse.ok(subjectService.resolve(userId, body.name()));
	}

	// ------------------------------------------------------------
	// 2. 과목 관리
	// ------------------------------------------------------------

	/**
	 * POST /api/subjects: 과목 직접 추가
	 * 1. 이름과 색상 검증 (입력 오류 400 VALIDATION_FAILED)
	 * 2. 새 과목을 201로 반환 (중복 409 SUBJECT_NAME_TAKEN, 한도 도달 422 SUBJECT_LIMIT)
	 */
	@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<ApiResponse<SubjectResponse>> create(
			@LoginUser UUID userId, @Valid @RequestBody SubjectCreateRequest body) {
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(ApiResponse.ok(subjectService.create(userId, body.name(), body.colorKey())));
	}

	/**
	 * PUT /{subjectId}: 과목 이름, 색상, 목록 위치 변경
	 * 1. 입력과 소유권 확인 (입력 오류 400 VALIDATION_FAILED, 대상 없음 404 SUBJECT_NOT_FOUND)
	 * 2. 변경한 과목을 200으로 반환 (중복 409 SUBJECT_NAME_TAKEN)
	 */
	@PutMapping(path = "/{subjectId}", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ApiResponse<SubjectResponse> update(
			@LoginUser UUID userId, @PathVariable UUID subjectId, @Valid @RequestBody SubjectUpdateRequest body) {
		return ApiResponse.ok(subjectService.update(userId, subjectId, body.name(), body.colorKey(), body.position()));
	}

	/**
	 * DELETE /{subjectId}: 과목 완전 삭제
	 * 1. 로그인 사용자의 과목인지 확인 (대상 없음 404 SUBJECT_NOT_FOUND)
	 * 2. 삭제 후 204 반환
	 */
	@DeleteMapping("/{subjectId}")
	public ResponseEntity<Void> delete(@LoginUser UUID userId, @PathVariable UUID subjectId) {
		subjectService.delete(userId, subjectId);
		return ResponseEntity.noContent().build();
	}
}
