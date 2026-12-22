package com.wuxiamate.studyagent.controller;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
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
import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.response.ApiResponse;
import com.wuxiamate.studyagent.catalog.StudyAgentCatalog;
import com.wuxiamate.studyagent.dto.CurriculumDraft;
import com.wuxiamate.studyagent.dto.CurriculumRequest;
import com.wuxiamate.studyagent.dto.CurriculumResponse;
import com.wuxiamate.studyagent.dto.StudyTargetResponse;
import com.wuxiamate.studyagent.service.CurriculumDraftService;
import com.wuxiamate.studyagent.service.CurriculumService;

import com.wuxiamate.studyagent.service.InformationExamSchedule;
import com.wuxiamate.studyagent.service.StudyCompletionService;
import com.wuxiamate.studyagent.service.StudyExtraService;
import com.wuxiamate.studyagent.service.StudyMaterialService;
import com.wuxiamate.studyagent.service.StudyNoteService;
import com.wuxiamate.studyagent.service.StudyOrderService;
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
	private final StudyAgentCatalog studyAgentCatalog;
	private final InformationExamSchedule schedule;
	private final StudyProgress studyProgress;
	private final CurriculumDraftService curriculumDraftService;
	private final StudyMaterialService studyMaterialService;
	private final StudyOrderService studyOrderService;
	private final StudyNoteService studyNoteService;
	private final StudyExtraService studyExtraService;
	private final StudyCompletionService studyCompletionService;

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

	/** 1. 담은 계획의 할 일·시간 배분·강의 반환, 에이전트로 담지 않은 계획은 data=null */
	@GetMapping("/plans/{planId}")
	public ResponseEntity<ApiResponse<StudyProgress.Detail>> plan(@LoginUser UUID userId, @PathVariable UUID planId) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(studyProgress.detail(userId, planId).orElse(null)));
	}

	/** 1. 자료실에 보여 줄 과목·단원과 자료가 있는 단원의 단계 수, 내가 완료한 부분 반환 */
	@GetMapping("/materials")
	public ResponseEntity<ApiResponse<List<StudyMaterialService.SubjectUnits>>> materials(@LoginUser UUID userId,
			@RequestParam int stage) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(studyCompletionService.overview(userId, stage)));
	}

	/** 1. 단원의 학습 자료나 기출 유형 문제를 완료로 표시하거나 취소, 없는 단원이면 400 VALIDATION_FAILED */
	@PutMapping("/materials/{unitKey}/completion")
	public ApiResponse<Void> complete(@LoginUser UUID userId, @PathVariable String unitKey,
			@Valid @RequestBody StudyCompletionService.Request request) {
		studyCompletionService.check(userId, unitKey, request);
		return ApiResponse.ok(null);
	}

	/** 1. 계획의 단원 번호로 학습 자료 반환, 아직 만들지 않은 단원은 data=null */
	@GetMapping("/materials/{unitKey}")
	public ApiResponse<StudyMaterialService.Material> material(@LoginUser UUID userId,
			@PathVariable String unitKey, @RequestParam int stage) {
		return ApiResponse.ok(studyMaterialService.find(stage, unitKey).orElse(null));
	}

	/** 1. 단원 학습 자료를 PDF 파일로 내려보냄, 파일이 없는 단원은 404 NOT_FOUND */
	@GetMapping("/materials/{unitKey}/pdf")
	public ResponseEntity<Resource> materialPdf(@LoginUser UUID userId, @PathVariable String unitKey,
			@RequestParam int stage) {
		return download(studyMaterialService.pdf(stage, unitKey)
				.orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND)));
	}

	/** 1. 단원의 기출 유형 20문제를 PDF로 인쇄해 내려보냄 (문제가 없는 단원 404 NOT_FOUND, 인쇄 실패 502 STUDY_PDF_FAILED) */
	@GetMapping("/materials/{unitKey}/questions/pdf")
	public ResponseEntity<Resource> questionPdf(@LoginUser UUID userId, @PathVariable String unitKey,
			@RequestParam int stage) {
		return download(studyMaterialService.questionPdf(userId, stage, unitKey));
	}

	/** 1. 다 만든 내 추가 학습자료를 PDF로 인쇄해 내려보냄 (없으면 404 NOT_FOUND, 인쇄 실패 502 STUDY_PDF_FAILED) */
	@GetMapping("/extras/{id}/pdf")
	public ResponseEntity<Resource> extraPdf(@LoginUser UUID userId, @PathVariable UUID id) {
		return download(studyExtraService.pdf(userId, id));
	}

	private static ResponseEntity<Resource> download(StudyMaterialService.Pdf pdf) {
		return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF).cacheControl(CacheControl.noCache())
				.header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
						.filename(pdf.fileName(), StandardCharsets.UTF_8).build().toString())
				.body(pdf.file());
	}

	/** 1. 단원의 내 추가 학습자료(개념집, 문제지) 목록 반환, unitKey를 빼면 필기나 실기의 모든 단원 */
	@GetMapping("/extras")
	public ResponseEntity<ApiResponse<List<StudyExtraService.Extra>>> extras(@LoginUser UUID userId,
			@RequestParam int stage, @RequestParam(required = false) String unitKey) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(studyExtraService.list(userId, stage, unitKey)));
	}

	/** 1. 다 만든 내 추가 학습자료 반환, 없으면 404 NOT_FOUND */
	@GetMapping("/extras/{id}")
	public ResponseEntity<ApiResponse<StudyExtraService.Extra>> extra(@LoginUser UUID userId, @PathVariable UUID id) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(studyExtraService.get(userId, id)));
	}

	/** 1. 문제은행에서 고른 난이도의 10문제를 뽑아 추가 문제지로 저장 */
	@PostMapping("/extras/questions")
	public ApiResponse<StudyExtraService.Extra> createQuestions(@LoginUser UUID userId,
			@Valid @RequestBody StudyExtraService.QuestionRequest request) {
		return ApiResponse.ok(studyExtraService.createQuestions(userId, request));
	}

	/** 1. 추가 개념집 만들기 시작 (하루 한도 초과 429 STUDY_AGENT_LIMIT), 완성은 목록 조회로 확인 */
	@PostMapping("/extras")
	public ApiResponse<StudyExtraService.Extra> createExtra(@LoginUser UUID userId,
			@Valid @RequestBody StudyExtraService.Request request) {
		return ApiResponse.ok(studyExtraService.create(userId, request));
	}

	/** 1. 공부할 단원 순서 반환 (저장하지 않음), 바람을 적었을 때만 하루 요청 한도 사용 (초과 429 STUDY_AGENT_LIMIT) */
	@PostMapping("/orders")
	public ApiResponse<StudyOrderService.Order> order(@LoginUser UUID userId,
			@Valid @RequestBody StudyOrderService.Request request) {
		return ApiResponse.ok(studyOrderService.order(userId, request));
	}

	/** 1. 시험 정보와 합격 후기로 정리한 비법 노트 반환, 필기(1)·실기(2)가 아니면 400 VALIDATION_FAILED */
	@GetMapping("/notes")
	public ApiResponse<StudyNoteService.Note> note(@LoginUser UUID userId, @RequestParam int stage) {
		return ApiResponse.ok(studyNoteService.find(stage));
	}

	/** 1. 종목 코드의 회차별 시험 일정 반환, 목록에 없는 종목이면 400 VALIDATION_FAILED */
	@GetMapping("/exam-schedules")
	public ApiResponse<InformationExamSchedule.Schedule> examSchedules(@LoginUser UUID userId,
			@RequestParam String code) {
		if (studyAgentCatalog.qualification(code).isEmpty()) throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		return ApiResponse.ok(schedule.get(code));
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
	 * 2. 분야·시험·단계·요청문·시작일·칸 검증 (오류 400 VALIDATION_FAILED)
	 * 3. 하루 요청 한도 초과면 429 STUDY_AGENT_LIMIT
	 * 4. 에이전트 결과 또는 규칙 기반 결과를 200으로 반환 (저장하지 않음)
	 */
	@PostMapping("/curricula")
	public ResponseEntity<ApiResponse<CurriculumResponse>> generate(@LoginUser UUID userId,
			@Valid @RequestBody CurriculumRequest request) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(curriculumService.generate(userId, request)));
	}

	// ------------------------------------------------------------
	// 3. 커리큘럼 수정과 완료
	// ------------------------------------------------------------

	/** 1. 고친 계획의 시간 배분과 이어 볼 강의 구간을 다시 계산 (AI와 하루 요청 한도를 쓰지 않음, 저장하지 않음) */
	@PostMapping("/curricula/recalculate")
	public ResponseEntity<ApiResponse<List<CurriculumResponse.Item>>> recalculate(@LoginUser UUID userId,
			@Valid @RequestBody CurriculumDraft draft) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(curriculumDraftService.recalculate(userId, draft)));
	}

	/**
	 * 커리큘럼 완료
	 * 1. 모든 계획을 한 번에 저장하고 담은 개수 반환
	 * 2. 하나라도 겹치면 저장하지 않고 409 PLAN_OVERLAP과 겹친 계획 목록 반환
	 * 3. 같은 requestId를 다시 받으면 저장하지 않고 처음 결과 반환
	 */
	@PostMapping("/curricula/save")
	public ApiResponse<CurriculumDraftService.Saved> save(@LoginUser UUID userId, @Valid @RequestBody CurriculumDraft draft) {
		return ApiResponse.ok(curriculumDraftService.save(userId, draft));
	}
}
