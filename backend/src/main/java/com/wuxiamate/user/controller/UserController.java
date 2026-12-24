package com.wuxiamate.user.controller;

import java.util.List;
import java.util.Map;
import com.wuxiamate.auth.service.AuthService;
import com.wuxiamate.terms.RequiredTermsService;
import com.wuxiamate.terms.dto.response.TermsItemResponse;
import com.wuxiamate.auth.dto.request.SignupTermsRequest;
import java.util.UUID;

import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.wuxiamate.auth.dto.request.NicknameCheckRequest;
import com.wuxiamate.auth.dto.response.NicknameCheckResponse;
import com.wuxiamate.global.annotation.LoginUser;
import com.wuxiamate.focus.enums.SessionKind;
import com.wuxiamate.global.response.ApiResponse;
import com.wuxiamate.user.dto.request.DailyGoalRequest;
import com.wuxiamate.user.dto.request.MarketingConsentRequest;
import com.wuxiamate.user.dto.request.OccupationRequest;
import com.wuxiamate.user.dto.request.TrainingSetupRequest;
import com.wuxiamate.user.dto.response.DailyGoalResponse;
import com.wuxiamate.user.dto.response.MarketingConsentResponse;
import com.wuxiamate.user.dto.response.UserResponse;
import com.wuxiamate.user.service.DailyGoalService;
import com.wuxiamate.user.service.MarketingConsentService;
import com.wuxiamate.user.service.TrainingSetupService;
import com.wuxiamate.user.service.TrainingSetupService.SavedSetup;
import com.wuxiamate.user.service.UserService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * 로그인 사용자 설정 API
 * - 로그인 세션의 사용자 ID를 기준으로 무호, 직업, 하루 순공 목표, 마케팅 수신 관리
 * - 응답 캐시 금지
 */
@RestController
@RequestMapping("/api/users/me")
@RequiredArgsConstructor
public class UserController {

	private final AuthService authService;
	private final UserService userService;
	private final TrainingSetupService trainingSetupService;

	private final RequiredTermsService requiredTermsService;

	@GetMapping("/terms")
	public ResponseEntity<ApiResponse<List<TermsItemResponse>>> pendingTerms(@LoginUser UUID userId) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse.ok(
				requiredTermsService.pending(userId).stream().map(TermsItemResponse::of).toList()));
	}

	@PostMapping("/terms")
	public ResponseEntity<Void> acceptTerms(@LoginUser UUID userId, @Valid @RequestBody SignupTermsRequest request) {
		requiredTermsService.accept(userId, request);
		return ResponseEntity.noContent().build();
	}

	@DeleteMapping
	public ResponseEntity<ApiResponse<Map<String, String>>> withdraw(@LoginUser UUID userId, HttpServletRequest request) {
		String url = authService.startWithdrawal(userId, request.getSession(false));
		if (url == null) return ResponseEntity.noContent().build();
		return ResponseEntity.accepted().cacheControl(CacheControl.noStore()).body(ApiResponse.ok(Map.of("url", url)));
	}

	@GetMapping("/training-setup/{kind}")
	public ResponseEntity<ApiResponse<SavedSetup>> trainingSetup(@LoginUser UUID userId, @PathVariable SessionKind kind) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(trainingSetupService.get(userId, kind)));
	}

	@PutMapping("/training-setup/{kind}")
	public ApiResponse<SavedSetup> trainingSetup(@LoginUser UUID userId, @PathVariable SessionKind kind,
			@Valid @RequestBody TrainingSetupRequest request) {
		return ApiResponse.ok(trainingSetupService.save(userId, kind, request));
	}
	private final DailyGoalService dailyGoalService;
	private final MarketingConsentService marketingConsentService;

	// ------------------------------------------------------------
	// 1. 무호 확인·변경, 직업 변경
	// ------------------------------------------------------------

	/**
	 * POST /nickname-check: 새 무호 사용 가능 여부 조회
	 * 1. 로그인 세션에서 사용자 ID 주입 (세션 없으면 401 UNAUTHENTICATED)
	 * 2. 요청 무호의 앞뒤 공백 제거 후 2~12자 검증 (실패 시 400 VALIDATION_FAILED)
	 * 3. 본인을 제외하고 대소문자를 무시해 중복 조회
	 * 4. 200 응답의 available에 사용 가능 여부 반환
	 */
	@PostMapping(path = "/nickname-check", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<ApiResponse<NicknameCheckResponse>> checkNickname(
			@LoginUser UUID userId,
			@Valid @RequestBody NicknameCheckRequest body) {
		boolean available = userService.isNicknameAvailableForUser(userId, body.nickname());

		return ResponseEntity.ok()
				.cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(new NicknameCheckResponse(available)));
	}

	/**
	 * PATCH /nickname: 로그인 사용자의 무호 변경
	 * 1. 로그인 세션에서 사용자 ID 주입 (세션 없으면 401 UNAUTHENTICATED)
	 * 2. 요청 무호의 앞뒤 공백 제거 후 2~12자 검증 (실패 시 400 VALIDATION_FAILED)
	 * 3. 사용자 ID와 무호를 서비스로 전달 (사용자 없음 404 USER_NOT_FOUND, 무호 중복 409 NICKNAME_TAKEN)
	 * 4. 200 응답에 변경된 사용자 정보 반환
	 */
	@PatchMapping(path = "/nickname", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<ApiResponse<UserResponse>> changeNickname(
			@LoginUser UUID userId,
			@Valid @RequestBody NicknameCheckRequest body) {
		UserResponse user = userService.changeNickname(userId, body.nickname());

		return ResponseEntity.ok()
				.cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(user));
	}

	/**
	 * PATCH /occupation: 로그인 사용자의 직업 입력 또는 변경
	 * 1. 로그인 세션에서 사용자 ID 주입 (세션 없으면 401 UNAUTHENTICATED)
	 * 2. 직업 코드 검증 (누락·목록에 없는 값이면 400 VALIDATION_FAILED)
	 * 3. 200 응답에 변경된 사용자 정보 반환 (사용자 없음 404 USER_NOT_FOUND)
	 */
	@PatchMapping(path = "/occupation", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<ApiResponse<UserResponse>> changeOccupation(
			@LoginUser UUID userId,
			@Valid @RequestBody OccupationRequest body) {
		UserResponse user = userService.changeOccupation(userId, body.occupation());

		return ResponseEntity.ok()
				.cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(user));
	}

	// ------------------------------------------------------------
	// 2. 하루 순공 목표 이력 조회 및 저장
	// ------------------------------------------------------------

	/**
	 * GET /daily-goals: 로그인 사용자의 목표 이력 조회
	 * 1. 로그인 세션에서 사용자 ID 주입 (세션 없으면 401 UNAUTHENTICATED)
	 * 2. 200 응답에 적용 시작일 오름차순 이력 반환
	 */
	@GetMapping("/daily-goals")
	public ResponseEntity<ApiResponse<List<DailyGoalResponse>>> getDailyGoals(@LoginUser UUID userId) {
		return ResponseEntity.ok()
				.cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(dailyGoalService.getHistory(userId)));
	}

	/**
	 * PUT /daily-goals/today: 오늘 하루 순공 목표 저장
	 * 1. 로그인 세션에서 사용자 ID 주입 (세션 없으면 401 UNAUTHENTICATED)
	 * 2. 목표 분을 60~1440 사이의 정수로 검증 (실패 시 400 VALIDATION_FAILED)
	 * 3. 서비스 시간대의 오늘 날짜에 목표 저장 후 200 응답으로 적용 시작일과 목표 분 반환
	 */
	@PutMapping(path = "/daily-goals/today", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<ApiResponse<DailyGoalResponse>> saveTodayDailyGoal(
			@LoginUser UUID userId, @Valid @RequestBody DailyGoalRequest body) {
		DailyGoalResponse goal = dailyGoalService.saveToday(userId, body.goalMinutes().shortValueExact());
		return ResponseEntity.ok()
				.cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(goal));
	}

	// ------------------------------------------------------------
	// 3. 마케팅 수신 동의 조회 및 변경
	// ------------------------------------------------------------

	/**
	 * GET /marketing-consent: 현재 마케팅 수신 여부 조회
	 * 1. 로그인 세션의 사용자 ID로 조회 (미로그인 401 UNAUTHENTICATED)
	 * 2. 200 응답에 수신 동의 상태와 시행 약관 정보 반환
	 */
	@GetMapping("/marketing-consent")
	public ResponseEntity<ApiResponse<MarketingConsentResponse>> getMarketingConsent(@LoginUser UUID userId) {
		return ResponseEntity.ok()
				.cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(marketingConsentService.getConsent(userId)));
	}

	/**
	 * PUT /marketing-consent: 마케팅 수신 동의 또는 철회
	 * 1. 로그인 세션과 요청 본문 검증 (미로그인 401 UNAUTHENTICATED, 입력 누락 400 VALIDATION_FAILED)
	 * 2. 약관 버전과 선택을 서비스에 전달 (버전 불일치 409 TERMS_VERSION_OUTDATED, 사용자 없음 404 USER_NOT_FOUND)
	 * 3. 200 응답에 반영된 수신 상태와 시행 약관 정보 반환
	 */
	@PutMapping(path = "/marketing-consent", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<ApiResponse<MarketingConsentResponse>> saveMarketingConsent(
			@LoginUser UUID userId, @Valid @RequestBody MarketingConsentRequest body) {
		MarketingConsentResponse consent = marketingConsentService.saveConsent(userId, body.agreed(), body.version());
		return ResponseEntity.ok()
				.cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(consent));
	}
}
