package com.wuxiamate.global.config;

import java.util.List;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.wuxiamate.global.interceptor.LoginInterceptor;
import com.wuxiamate.global.resolver.LoginUserArgumentResolver;

import lombok.RequiredArgsConstructor;

@Configuration
// Spring MVC에 로그인 검사와 @LoginUser 인자 처리를 등록한다.
public class WebConfig implements WebMvcConfigurer {

    private final LoginInterceptor loginInterceptor;
    private final LoginUserArgumentResolver loginUserResolver;

    public WebConfig(LoginInterceptor loginInterceptor, LoginUserArgumentResolver loginUserResolver) {
        this.loginInterceptor = loginInterceptor;
        this.loginUserResolver = loginUserResolver;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 기본적으로 /api/**는 로그인 세션을 검사한다.
        // 로그인 시작·콜백·가입과 로그아웃, 로컬 개발용 경로는 이 검사에서 제외한다.
        registry.addInterceptor(loginInterceptor)
                .addPathPatterns("/api/**")
                .excludePathPatterns(
                        "/api/auth/oauth/**",
                        "/api/auth/signup",
                        "/api/auth/logout",
                        "/api/dev/**");
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        // 컨트롤러의 @LoginUser Long 인자에 인증된 사용자 ID를 넣을 수 있도록 등록한다.
        resolvers.add(loginUserResolver);
    }
}
