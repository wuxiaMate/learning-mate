package com.wuxiamate.auth.controller;

import java.util.UUID;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.wuxiamate.auth.dto.request.NicknameCheckRequest;
import com.wuxiamate.auth.dto.request.OAuthCallbackRequest;
import com.wuxiamate.auth.dto.request.SignupRequest;
import com.wuxiamate.auth.dto.request.SignupTermsRequest;
import com.wuxiamate.auth.dto.response.AuthorizeUrlResponse;
import com.wuxiamate.auth.dto.response.NicknameCheckResponse;
import com.wuxiamate.auth.dto.response.OAuthCallbackResponse;
import com.wuxiamate.auth.dto.response.RecoveryResponse;
import com.wuxiamate.auth.oauth.OAuthProvider;
import com.wuxiamate.auth.service.AuthService;
import com.wuxiamate.global.annotation.LoginUser;
import com.wuxiamate.global.response.ApiResponse;
import com.wuxiamate.user.dto.response.UserResponse;
import com.wuxiamate.user.service.UserService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * 소셜 로그인·가입·로그인 상태 API (/api/auth)
 * - 인증 응답은 모두 Cache-Control: no-store (브라우저·프록시 캐시 방지)
 * - 로그인 전 API(/oauth/**, /signup/**, /recovery/**, /logout)는 WebConfig에서 로그인 검사 제외
 * - JSON 요청은 consumes로 Content-Type을 application/json으로 제한, @Valid로 DTO 제약 검사
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

	private final AuthService authService;
	private final UserService userService;

	// ------------------------------------------------------------
	// 1. 소셜 로그인
	// ------------------------------------------------------------

	/**
	 * GET /oauth/{provider}/authorize-url: 제공자 로그인 화면 주소 발급
	 * 1. 경로의 provider 문자열 → OAuthProvider 변환 (지원하지 않으면 400 UNSUPPORTED_PROVIDER)
	 * 2. 세션이 없으면 새로 만들어 state 저장용으로 전달
	 * 3. 200, data.url → 프론트가 브라우저를 그 주소로 이동
	 */
	@GetMapping("/oauth/{provider}/authorize-url")
	public ResponseEntity<ApiResponse<AuthorizeUrlResponse>> getAuthorizeUrl(@PathVariable("provider") String provider,
			HttpServletRequest request) {
		OAuthProvider selected = OAuthProvider.fromPath(provider);
		String url = authService.authorizeUrl(selected, request.getSession());

		return ResponseEntity
				.ok()
				.cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(new AuthorizeUrlResponse(url)));
	}

	/**
	 * POST /oauth/{provider}/callback: 콜백 화면이 보낸 인가 코드·state 처리
	 * - 인가 코드: 제공자가 발급, 액세스 토큰 교환에 1회만 사용
	 * 1. 제공자·code·state와 요청(세션 조회, 로그인 시 세션 ID 변경용)을 서비스로 전달
	 * 2. 활동 중인 회원이면 LOGGED_IN, 처음 온 사용자면 SIGNUP_REQUIRED,
	 *    탈퇴 신청 후 30일 이내면 RECOVERY_AVAILABLE
	 * 3. 모두 200, 결과는 data.status로 구분
	 */
	@PostMapping(path = "/oauth/{provider}/callback", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<ApiResponse<OAuthCallbackResponse>> callback(
			@PathVariable String provider,
			@Valid @RequestBody OAuthCallbackRequest body,
			HttpServletRequest request) {
		var response = authService.callback(OAuthProvider.fromPath(provider), body.code(), body.state(), request);

		return ResponseEntity
				.ok()
				.cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(response));
	}

	// ------------------------------------------------------------
	// 2. 가입 (약관 동의 → 무호 확인 → 문파 선택 후 계정 생성)
	// ------------------------------------------------------------

	/**
	 * POST /signup/terms: 가입 1단계, 약관 항목별 결정 보관
	 * 1. 항목별 결정(type, version, agreed)을 가입 대기 세션에 보관
	 * 2. 204 No Content, 계정은 아직 만들지 않음 (가입 완료 때 동의 이력과 함께 생성)
	 */
	@PostMapping(path = "/signup/terms", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<Void> agreeTerms(
			@Valid @RequestBody SignupTermsRequest body,
			HttpServletRequest request) {
		authService.agreeTerms(body.agreements(), request);
		return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
	}

	/**
	 * POST /signup/nickname-check: 가입 2단계 입력 중, 무호 사용 가능 여부
	 * - 요청 무호는 가입 완료와 같은 규칙: 공백 제거, 2~12자 검사(400 VALIDATION_FAILED)
	 * 1. 가입 대기 중인 사람만 확인 가능 (없으면 400 SIGNUP_SESSION_EXPIRED)
	 * 2. 200, data.available: 쓸 수 있으면 true, 이미 쓰는 무호면 false
	 *    - 이미 쓰는 무호도 확인 자체는 성공이라 409가 아닌 200
	 */
	@PostMapping(path = "/signup/nickname-check", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<ApiResponse<NicknameCheckResponse>> checkNickname(
			@Valid @RequestBody NicknameCheckRequest body,
			HttpServletRequest request) {
		boolean available = authService.checkNickname(body.nickname(), request);

		return ResponseEntity
				.ok()
				.cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(new NicknameCheckResponse(available)));
	}

	/**
	 * POST /signup: 가입 완료, 무호·직업·문파로 계정 생성 후 로그인
	 * 1. 무호·직업·문파 + 세션의 소셜 계정 정보·약관 동의로 계정 생성
	 *    - 설정·성장(내공 0, 삼류)·하루 목표(120분)도 함께 생성
	 * 2. 201 Created, data는 로그인한 사용자 정보
	 *    - 무호 중복 409 NICKNAME_TAKEN, 약관 미동의 400 등 예외는 서비스에서 결정
	 */
	@PostMapping(path = "/signup", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<ApiResponse<UserResponse>> signup(
			@Valid @RequestBody SignupRequest body,
			HttpServletRequest request) {
		return ResponseEntity
				.status(HttpStatus.CREATED)
				.cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(
						authService.signup(body.nickname(), body.occupation(), body.sect(), request)));
	}

	// ------------------------------------------------------------
	// 3. 탈퇴 계정 복구 (콜백이 RECOVERY_AVAILABLE을 준 뒤)
	// ------------------------------------------------------------

	/**
	 * GET /recovery: 복구 화면 정보
	 * 1. 세션의 복구 대기 정보로 옛 계정 조회
	 * 2. 200, data.nickname(옛 무호), data.recoverableUntil(복구 가능 마지막 시각)
	 *    - 복구 대기 정보 없음·30일 지남이면 400 RECOVERY_SESSION_EXPIRED
	 */
	@GetMapping("/recovery")
	public ResponseEntity<ApiResponse<RecoveryResponse>> recovery(HttpServletRequest request) {
		return ResponseEntity
				.ok()
				.cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(authService.recovery(request)));
	}

	/**
	 * POST /recovery/restore: [복구], 탈퇴 신청 철회 후 로그인
	 * 1. 상태를 되돌리고 로그인 세션 설정
	 * 2. 200, data는 로그인한 사용자 정보 (기록·내공·무호 그대로)
	 */
	@PostMapping("/recovery/restore")
	public ResponseEntity<ApiResponse<UserResponse>> restoreAccount(HttpServletRequest request) {
		return ResponseEntity
				.ok()
				.cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(authService.restoreAccount(request)));
	}

	/**
	 * POST /recovery/restart: [새로 시작], 옛 계정 영구 삭제 후 가입 시작
	 * 1. 옛 계정과 모든 기록 삭제, 같은 소셜 프로필로 가입 대기
	 * 2. 200, data.status = SIGNUP_REQUIRED, data.suggestedNickname → 약관 동의부터 진행
	 */
	@PostMapping("/recovery/restart")
	public ResponseEntity<ApiResponse<OAuthCallbackResponse>> restartAccount(HttpServletRequest request) {
		return ResponseEntity
				.ok()
				.cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(authService.restartAccount(request)));
	}

	// ------------------------------------------------------------
	// 4. 로그인 상태
	// ------------------------------------------------------------

	/**
	 * GET /me: 로그인 사용자 정보 조회
	 * 1. LoginInterceptor가 로그인 확인 (안 됐으면 401 UNAUTHENTICATED)
	 * 2. @LoginUser로 세션의 사용자 ID 주입
	 * 3. 200, 무호와 연결된 소셜 로그인 제공자
	 */
	@GetMapping("/me")
	public ResponseEntity<ApiResponse<UserResponse>> me(@LoginUser UUID userId) {
		return ResponseEntity
				.ok()
				.cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(userService.getUser(userId)));
	}

	/**
	 * POST /logout: 지금 브라우저의 로그인 종료
	 * 1. 현재 세션이 있으면 무효화 (다른 브라우저·기기의 로그인은 유지)
	 * 2. 세션이 없어도 204 No Content
	 */
	@PostMapping("/logout")
	public ResponseEntity<Void> logout(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		if (session != null) {
			session.invalidate();
		}
		return ResponseEntity.noContent().build();
	}
}
