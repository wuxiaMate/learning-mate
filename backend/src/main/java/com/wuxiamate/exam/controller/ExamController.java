package com.wuxiamate.exam.controller;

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
import org.springframework.web.bind.annotation.RestController;

import com.wuxiamate.exam.dto.request.ExamSaveRequest;
import com.wuxiamate.exam.dto.response.ExamResponse;
import com.wuxiamate.exam.service.ExamService;
import com.wuxiamate.global.annotation.LoginUser;
import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.response.ApiResponse;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** 로그인 사용자 시험 관리 API */
@RestController
@RequestMapping("/api/exams")
@RequiredArgsConstructor
public class ExamController {

	private final ExamService examService;

	// ------------------------------------------------------------
	// 1. 시험 목록
	// ------------------------------------------------------------

	/**
	 * 내 시험 목록 조회
	 * 1. 로그인 세션 확인 (미로그인 401 UNAUTHENTICATED)
	 * 2. 삭제되지 않은 시험과 연결 과목 ID 목록을 200으로 반환
	 */
	@GetMapping
	public ResponseEntity<ApiResponse<List<ExamResponse>>> list(@LoginUser UUID userId) {
		return ResponseEntity.ok()
				.cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(examService.list(userId)));
	}

	// ------------------------------------------------------------
	// 2. 시험 등록·수정·삭제
	// ------------------------------------------------------------

	/**
	 * 시험 등록
	 * 1. 이름, 날짜, 과목 ID 형식 검증 (오류 400 VALIDATION_FAILED)
	 * 2. 소유 과목만 연결하고 시험 반환 (성공 201, 사용할 수 없는 과목 404 SUBJECT_NOT_FOUND)
	 */
	@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<ApiResponse<ExamResponse>> create(
			@LoginUser UUID userId, @Valid @RequestBody ExamSaveRequest body) {
		return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(examService.create(userId, body)));
	}

	/**
	 * 시험 정보 및 연결 과목 교체
	 * 1. 입력과 시험 ID 형식 검증 (오류 400 VALIDATION_FAILED)
	 * 2. 소유 시험을 수정해 200 반환 (대상 없음 404 EXAM_NOT_FOUND, 과목 없음 404 SUBJECT_NOT_FOUND)
	 */
	@PutMapping(path = "/{examId}", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ApiResponse<ExamResponse> update(
			@LoginUser UUID userId, @PathVariable String examId, @Valid @RequestBody ExamSaveRequest body) {
		return ApiResponse.ok(examService.update(userId, parseExamId(examId), body));
	}

	/**
	 * 시험 숨김 삭제
	 * 1. 시험 ID 형식 검증 (오류 400 VALIDATION_FAILED)
	 * 2. 소유 시험을 숨기고 204 반환 (대상 없음 404 EXAM_NOT_FOUND)
	 */
	@DeleteMapping("/{examId}")
	public ResponseEntity<Void> delete(@LoginUser UUID userId, @PathVariable String examId) {
		examService.delete(userId, parseExamId(examId));
		return ResponseEntity.noContent().build();
	}

	/**
	 * URL의 시험 ID를 UUID로 변환
	 * 1. 36자 UUID 표기와 일치하는 값만 사용 (형식 오류 400 VALIDATION_FAILED)
	 */
	private UUID parseExamId(String value) {
		try {
			UUID id = UUID.fromString(value);
			if (id.toString().equalsIgnoreCase(value)) {
				return id;
			}
		} catch (IllegalArgumentException exception) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		}
		throw new BusinessException(ErrorCode.VALIDATION_FAILED);
	}
}
