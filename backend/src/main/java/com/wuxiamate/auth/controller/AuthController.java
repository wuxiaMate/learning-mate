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

import com.wuxiamate.auth.dto.request.OAuthCallbackRequest;
import com.wuxiamate.auth.dto.request.SignupRequest;
import com.wuxiamate.auth.dto.request.SignupTermsRequest;
import com.wuxiamate.auth.dto.response.AuthorizeUrlResponse;
import com.wuxiamate.auth.dto.response.OAuthCallbackResponse;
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

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

	private final AuthService authService;
	private final UserService userService;

	// 소셜 로그인 화면 이동용 인가 URL 반환
	@GetMapping("/oauth/{provider}/authorize-url")
	public ResponseEntity<ApiResponse<AuthorizeUrlResponse>> getAuthorizeUrl(@PathVariable("provider") String provider,
			HttpServletRequest request) {
		// 경로의 provider 문자열 → OAuthProvider 변환
		OAuthProvider selected = OAuthProvider.fromPath(provider);

		// 콜백 state 검증용 세션 사용, 없으면 새로 생성
		String url = authService.authorizeUrl(selected, request.getSession());

		return ResponseEntity
				.ok()
				.cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(new AuthorizeUrlResponse(url)));
	}

	// 콜백 화면이 보낸 인가 코드·state 수신
	// - 인가 코드: 제공자 발급, 액세스 토큰 교환 시 1회 사용
	// - consumes: 요청 Content-Type을 application/json으로 제한
	// - @RequestBody: JSON → DTO 변환, @Valid: DTO 제약 검사
	@PostMapping(path = "/oauth/{provider}/callback", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<ApiResponse<OAuthCallbackResponse>> callback(
			@PathVariable String provider,
			@Valid @RequestBody OAuthCallbackRequest body,
			HttpServletRequest request) {

		// 제공자 enum, code, state 전달
		// request 전달: 서비스에서 세션 조회, 로그인 성공 시 세션 ID 변경용
		var response = authService.callback(
				OAuthProvider.fromPath(provider),
				body.code(),
				body.state(),
				request
			);

		// 로그인 완료·가입 필요 모두 200 OK, 결과는 data에 담음
		// Cache-Control: no-store로 인증 응답 캐시 방지
		return ResponseEntity
				.ok()
				.cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(response));
	}

	// 가입 1단계: 약관 동의 결정을 가입 대기 세션에 보관, 204 No Content
	// - 계정 생성은 가입 완료(/signup) 때 동의 이력과 함께
	@PostMapping(path = "/signup/terms", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<Void> agreeTerms(
			@Valid @RequestBody SignupTermsRequest body,
			HttpServletRequest request) {
		authService.agreeTerms(body.agreements(), request);
		return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
	}

	// 가입 완료: 무호 + 세션의 소셜 계정 정보·약관 동의로 계정 생성, 201 Created
	@PostMapping(path = "/signup", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<ApiResponse<UserResponse>> signup(
			@Valid @RequestBody SignupRequest body,
			HttpServletRequest request) {
		return ResponseEntity
				.status(HttpStatus.CREATED)
				.cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(authService.signup(body.nickname(), request)));
	}

	// 로그인 사용자 정보 조회 (@LoginUser: 인증된 사용자 ID 주입)
	@GetMapping("/me")
	public ResponseEntity<ApiResponse<UserResponse>> me(@LoginUser UUID userId) {
		return ResponseEntity
				.ok()
				.cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(userService.getUser(userId)));
	}

	// 현재 세션 무효화, 세션이 없어도 204 No Content
	@PostMapping("/logout")
	public ResponseEntity<Void> logout(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		if (session != null) {
			session.invalidate();
		}
		return ResponseEntity.noContent().build();
	}
}
