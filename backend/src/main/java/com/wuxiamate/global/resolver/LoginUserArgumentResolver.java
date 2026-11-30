package com.wuxiamate.global.resolver;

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
		return parameter.hasParameterAnnotation(LoginUser.class)
				&& parameter.getParameterType() == Long.class;
	}

	@Override
	public Object resolveArgument(MethodParameter parameter,
			ModelAndViewContainer container,
			NativeWebRequest request,
			WebDataBinderFactory binderFactory) {
		Object userId = request.getAttribute(SessionConst.LOGIN_USER_ID, RequestAttributes.SCOPE_REQUEST);
		if (!(userId instanceof Long)) {
			throw new BusinessException(ErrorCode.UNAUTHENTICATED);
		}
		return userId;
	}
}
