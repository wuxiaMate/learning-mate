package com.wuxiamate.global.interceptor;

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
		HttpSession session = request.getSession(false);
		if (session == null || !(session.getAttribute(SessionConst.LOGIN_USER_ID) instanceof Long userId)) {
			throw new BusinessException(ErrorCode.UNAUTHENTICATED);
		}
		request.setAttribute(SessionConst.LOGIN_USER_ID, userId);
		return true;
	}
}
