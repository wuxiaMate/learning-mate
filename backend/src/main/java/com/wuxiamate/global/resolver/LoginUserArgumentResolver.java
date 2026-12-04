package com.wuxiamate.global.resolver;

import java.util.UUID;

import org.springframework.core.MethodParameter;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import com.wuxiamate.global.annotation.LoginUser;
import com.wuxiamate.global.constant.SessionConst;
import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;

@Component
public class LoginUserArgumentResolver implements HandlerMethodArgumentResolver {

	@Override
	public boolean supportsParameter(MethodParameter parameter) {
		// @LoginUser가 붙은 UUID 인자에만 이 Resolver를 적용한다.
		return parameter.hasParameterAnnotation(LoginUser.class)
				&& parameter.getParameterType() == UUID.class;
	}

	@Override
	public Object resolveArgument(MethodParameter parameter,
			ModelAndViewContainer container,
			NativeWebRequest request,
			WebDataBinderFactory binderFactory) {
		// 인터셉터가 현재 요청에 넣어 둔 ID를 읽어 컨트롤러 인자로 넘긴다.
		Object userId = request.getAttribute(SessionConst.LOGIN_USER_ID, RequestAttributes.SCOPE_REQUEST);
		if (!(userId instanceof UUID)) {
			throw new BusinessException(ErrorCode.UNAUTHENTICATED);
		}
		return userId;
	}
}
