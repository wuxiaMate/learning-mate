package com.wuxiamate.global.interceptor;

import java.util.UUID;

import com.wuxiamate.terms.RequiredTermsService;
import com.wuxiamate.user.dao.UserDao;
import com.wuxiamate.user.dto.User;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import com.wuxiamate.global.constant.SessionConst;
import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

//컨트롤러 실행 전 로그인 여부 확인
@Component
@RequiredArgsConstructor
public class LoginInterceptor implements HandlerInterceptor {

	private final UserDao userDao;
	private final RequiredTermsService requiredTermsService;

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
		// 컨트롤러 실행 전 세션의 로그인 사용자 ID 확인, 없으면 401
		HttpSession session = request.getSession(false);
		if (session == null || !(session.getAttribute(SessionConst.LOGIN_USER_ID) instanceof UUID userId)) {
			throw new BusinessException(ErrorCode.UNAUTHENTICATED);
		}
		var user = userDao.findById(userId).orElse(null);
		if (user == null || user.getStatus() != User.Status.ACTIVE) {
			session.invalidate();
			throw new BusinessException(ErrorCode.UNAUTHENTICATED);
		}
		String path = request.getRequestURI().substring(request.getContextPath().length());
		boolean exempt = path.equals("/api/users/me/terms")
				|| ("DELETE".equals(request.getMethod()) && path.equals("/api/users/me"));
		if (!exempt && user.getRole() != User.Role.ADMIN) {
			String version = userId + ":" + requiredTermsService.requiredVersions();
			if (!version.equals(session.getAttribute("ACCEPTED_REQUIRED_TERMS"))) {
				if (!requiredTermsService.pending(userId).isEmpty()) throw new BusinessException(ErrorCode.RECONSENT_REQUIRED);
				session.setAttribute("ACCEPTED_REQUIRED_TERMS", version);
			}
		}
		// 검증한 ID를 요청 속성에 저장 (@LoginUser 인자 주입용)
		request.setAttribute(SessionConst.LOGIN_USER_ID, userId);
		return true;
	}
}