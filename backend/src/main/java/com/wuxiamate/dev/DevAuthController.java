package com.wuxiamate.dev;

import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.wuxiamate.global.constant.SessionConst;
import com.wuxiamate.global.response.ApiResponse;
import com.wuxiamate.user.dto.response.UserResponse;
import com.wuxiamate.user.service.UserService;

import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;

@Profile("local") // local 프로필에서만 개발용 컨트롤러를 등록한다.
@RestController
@RequestMapping("/api/dev")
@RequiredArgsConstructor
public class DevAuthController {
	
	private final UserService userService;
	
	@PostMapping("/login")
	public ApiResponse<UserResponse> login(@RequestBody DevLoginRequest request, HttpSession session){
		// 로컬 테스트용으로 기존 사용자를 조회하고 실제 로그인과 같은 키에 사용자 ID를 저장한다.
		UserResponse user = userService.getUser(request.userId());
		session.setAttribute(SessionConst.LOGIN_USER_ID, user.id());
		return ApiResponse.ok(user);
	}
}
