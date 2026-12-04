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

	// 프론트가 소셜 로그인 화면으로 이동할 때 사용할 인가 URL을 반환한다.
	@GetMapping("/oauth/{provider}/authorize-url")
	public ResponseEntity<ApiResponse<AuthorizeUrlResponse>> getAuthorizeUrl(@PathVariable("provider") String provider,
			HttpServletRequest request) {
		// 요청 경로의 provider 값을 지원하는 OAuthProvider로 변환한다.
		OAuthProvider selected = OAuthProvider.fromPath(provider);

		// 콜백에서 state를 검증할 수 있도록 기존 세션을 사용하고, 없으면 새로 만든다.
		String url = authService.authorizeUrl(selected, request.getSession());

		return ResponseEntity
				.ok()
				.cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(new AuthorizeUrlResponse(url)));
	}

	// Vue의 콜백 화면에서 보낸 인가 코드와 state를 받는다.
	// 인가 코드는 제공자가 발급하며, 백엔드가 액세스 토큰으로 교환할 때 한 번 사용한다.
	// consumes는 요청의 Content-Type을 제한한다. MediaType.APPLICATION_JSON_VALUE는 "application/json" 상수다.
	// @RequestBody는 JSON을 DTO로 변환하고, @Valid는 DTO의 제약 조건을 검사한다.
	@PostMapping(path = "/oauth/{provider}/callback", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<ApiResponse<OAuthCallbackResponse>> callback(
			@PathVariable String provider,
			@Valid @RequestBody OAuthCallbackRequest body,
			HttpServletRequest request) {

		// 경로에서 받은 제공자 문자열을 enum으로 바꾸고, DTO에서 꺼낸 code와 state를 전달한다.
		// 서비스에서 기존 세션을 조회하고 로그인 성공 시 세션 ID를 바꿀 수 있도록 request를 넘긴다.
		var response = authService.callback(
				OAuthProvider.fromPath(provider),
				body.code(),
				body.state(),
				request
			);

		// 로그인 완료와 가입 필요는 모두 200 OK로 응답하고, 결과를 공통 응답의 data에 담는다.
		// Cache-Control: no-store를 설정해 인증 응답이 캐시에 저장되지 않도록 한다.
		return ResponseEntity
				.ok()
				.cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(response));
	}

	// 무호를 받아 세션에 저장된 소셜 계정으로 가입을 완료하고 201 Created를 반환한다.
	@PostMapping(path = "/signup", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<ApiResponse<UserResponse>> signup(
			@RequestBody SignupRequest body,
			HttpServletRequest request) {
		return ResponseEntity
				.status(HttpStatus.CREATED)
				.cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(authService.signup(body.nickname(), request)));
	}

	// 로그인한 사용자의 정보를 조회한다. @LoginUser는 인증을 거친 요청에서 사용자 ID를 받는다.
	@GetMapping("/me")
	public ResponseEntity<ApiResponse<UserResponse>> me(@LoginUser UUID userId) {
		return ResponseEntity
				.ok()
				.cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(userService.getUser(userId)));
	}

	// 현재 세션을 무효화해 로그아웃한다. 세션이 이미 없어도 204 No Content로 응답한다.
	@PostMapping("/logout")
	public ResponseEntity<Void> logout(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		if (session != null) {
			session.invalidate();
		}
		return ResponseEntity.noContent().build();
	}
}
