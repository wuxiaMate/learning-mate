package com.wuxiamate.auth.controller;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.wuxiamate.auth.dto.response.AuthorizeUrlResponse;
import com.wuxiamate.auth.service.AuthService;
import com.wuxiamate.global.response.ApiResponse;

import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

	private final AuthService authService;

	@GetMapping("/oauth/{provider}/authorize-url")
	public ResponseEntity<ApiResponse<AuthorizeUrlResponse>> getAuthorizeUrl(@PathVariable("provider") String provider,
			HttpSession session) {
		if (!"kakao".equals(provider)) {
			ApiResponse<AuthorizeUrlResponse> error = new ApiResponse<>(
					false,
					null,
					new ApiResponse.ErrorBody(
							"UNSUPPORTED_PROVIDER",
							"현재 카카오 로그인만 사용할 수 있어요."
						)
					);
			return ResponseEntity.badRequest().body(error);
		}

		String url = authService.createKakaoAuthorizeUrl(session);

		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(ApiResponse.ok(new AuthorizeUrlResponse(url)));
	}
}
