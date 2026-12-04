package com.wuxiamate.global.interceptor;

import java.util.UUID;

import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import com.wuxiamate.global.constant.SessionConst;
import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@Component
public class LoginInterceptor implements HandlerInterceptor {

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
		// 컨트롤러 실행 전에 기존 세션에서 로그인 사용자 ID를 확인한다. 세션이나 ID가 없으면 401로 처리한다.
		HttpSession session = request.getSession(false);
		if (session == null || !(session.getAttribute(SessionConst.LOGIN_USER_ID) instanceof UUID userId)) {
			throw new BusinessException(ErrorCode.UNAUTHENTICATED);
		}
		// 검증한 ID를 현재 요청에 넣어 @LoginUser 인자를 채울 때 사용하도록 한다.
		request.setAttribute(SessionConst.LOGIN_USER_ID, userId);
		return true;
	}
}