package com.wuxiamate.auth.controller;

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

	@GetMapping("/oauth/{provider}/authorize-url")
	public ResponseEntity<ApiResponse<AuthorizeUrlResponse>> getAuthorizeUrl(@PathVariable("provider") String provider,
			HttpServletRequest request) {
		// 구글, 카카오, 네이버 선택
		OAuthProvider selected = OAuthProvider.fromPath(provider);

		String url = authService.authorizeUrl(selected, request.getSession());

		return ResponseEntity
				.ok()
				.cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(new AuthorizeUrlResponse(url)));
	}

	// HttpServletRequest 이거를 쓰는 이유는 뭐지? HttpSession 쓰다가 이거 쓰는 이유??
	@PostMapping(path = "/oauth/{provider}/callback", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<ApiResponse<OAuthCallbackResponse>> callback(
			@PathVariable String provider,
			@Valid @RequestBody OAuthCallbackRequest body,
			HttpServletRequest request) {

		var response = authService.callback(
				OAuthProvider.fromPath(provider),
				body.code(),
				body.state(),
				request
			);

		return ResponseEntity
				.ok()
				.cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(response));
	}

	@PostMapping(path = "/signup", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<ApiResponse<UserResponse>> signup(
			@RequestBody SignupRequest body,
			HttpServletRequest request) {
		return ResponseEntity
				.status(HttpStatus.CREATED)
				.cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(authService.signup(body.nickname(), request)));
	}

	@GetMapping("/me")
	public ResponseEntity<ApiResponse<UserResponse>> me(@LoginUser Long userId) {
		return ResponseEntity
				.ok()
				.cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(userService.getUser(userId)));
	}

	@PostMapping("/logout")
	public ResponseEntity<Void> logout(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		if (session != null) {
			session.invalidate();
		}
		return ResponseEntity.noContent().build();
	}
}
