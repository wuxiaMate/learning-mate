package com.wuxiamate.studyagent.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.wuxiamate.global.annotation.LoginUser;
import com.wuxiamate.global.response.ApiResponse;
import com.wuxiamate.studyagent.dto.CurriculumRequest;
import com.wuxiamate.studyagent.dto.CurriculumResponse;
import com.wuxiamate.studyagent.dto.StudyTargetResponse;
import com.wuxiamate.studyagent.service.CurriculumService;

import com.wuxiamate.studyagent.service.InformationExamSchedule;
import com.wuxiamate.studyagent.service.StudyProgress;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

/** 학습 에이전트 API (시험 종목 검색, 1주일 커리큘럼 생성) */
@Validated
@RestController
@RequestMapping("/api/study-agent")
@RequiredArgsConstructor
public class StudyAgentController {

	private final CurriculumService curriculumService;
	private final InformationExamSchedule schedule;
	private final StudyProgress studyProgress;

	@GetMapping("/progress")
	public ResponseEntity<ApiResponse<StudyProgress.History>> history(@LoginUser UUID userId,
			@RequestParam int stage) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse.ok(studyProgress.history(userId, stage)));
	}

	@PutMapping("/progress/{planId}")
	public ApiResponse<Void> report(@LoginUser UUID userId, @PathVariable UUID planId,
			@Valid @RequestBody StudyProgress.Feedback feedback) {
		studyProgress.report(userId, planId, feedback);
		return ApiResponse.ok(null);
	}

	@GetMapping("/information-exams")
	public ApiResponse<InformationExamSchedule.Schedule> informationExams(@LoginUser UUID userId) {
		return ApiResponse.ok(schedule.get());
	}

	// ------------------------------------------------------------
	// 1. 시험 종목 검색
	// ------------------------------------------------------------

	/**
	 * 시험 종목 검색
	 * 1. 로그인 세션 확인 (미로그인 401 UNAUTHENTICATED)
	 * 2. 검색어 40자 초과면 400 VALIDATION_FAILED
	 * 3. 국가자격 종목 목록에서 이름·별칭 일치 순으로 최대 20개 반환
	 */
	@GetMapping("/targets")
	public ResponseEntity<ApiResponse<List<StudyTargetResponse>>> targets(@LoginUser UUID userId,
			@RequestParam(name = "q", defaultValue = "") @Size(max = 40) String query) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(curriculumService.search(query)));
	}

	// ------------------------------------------------------------
	// 2. 커리큘럼 생성
	// ------------------------------------------------------------

	/**
	 * 1주일 커리큘럼 생성
	 * 1. 로그인 세션 확인 (미로그인 401 UNAUTHENTICATED)
	 * 2. 분야·시험·단계·직업·요청문·시작일·칸 검증 (오류 400 VALIDATION_FAILED)
	 * 3. 하루 요청 한도 초과면 429 STUDY_AGENT_LIMIT
	 * 4. 에이전트 결과 또는 규칙 기반 결과를 200으로 반환 (저장하지 않음)
	 */
	@PostMapping("/curricula")
	public ResponseEntity<ApiResponse<CurriculumResponse>> generate(@LoginUser UUID userId,
			@Valid @RequestBody CurriculumRequest request) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(curriculumService.generate(userId, request)));
	}
}
