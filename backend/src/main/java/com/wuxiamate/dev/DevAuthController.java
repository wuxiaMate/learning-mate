package com.wuxiamate.dev;

import java.util.Arrays;
import java.util.List;

import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.session.LoginSessions;
import com.wuxiamate.global.response.ApiResponse;
import com.wuxiamate.user.dto.response.UserResponse;
import com.wuxiamate.user.service.UserService;

import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;

// 비밀번호 없는 테스트 계정 입장
// - local: 내 PC와 개발 서버
// - test-login: 팀 비밀번호로 막아 둔 배포 서버
@Profile({"local", "test-login"})
@RestController
@RequestMapping("/api/dev")
@RequiredArgsConstructor
public class DevAuthController {

	private static final List<String> TEST_NICKNAMES = Arrays.asList("테스트 계정 A", "테스트 계정 B", "테스트 계정 C");

	private final UserService userService;
	private final Environment environment;
	
	/**
	 * 테스트 계정 입장
	 * 1. local이 아니면 테스트 계정 A·B·C만 허용, 다른 무호는 USER_NOT_FOUND (실제 회원으로 입장 방지)
	 * 2. 무호로 기존 사용자 조회
	 * 3. 실제 로그인과 같은 세션 키에 사용자 ID 저장
	 */
	@PostMapping("/login")
	public ApiResponse<UserResponse> login(@RequestBody DevLoginRequest request, HttpSession session){
		if (!environment.acceptsProfiles(Profiles.of("local"))
				&& !TEST_NICKNAMES.contains(request.nickname())) {
			throw new BusinessException(ErrorCode.USER_NOT_FOUND);
		}
		UserResponse user = userService.getUserByNickname(request.nickname());
		LoginSessions.store(session, user.id());
		return ApiResponse.ok(user);
	}
}
