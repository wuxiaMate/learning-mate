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
// 로그인 검사 인터셉터와 @LoginUser 인자 처리 등록
public class WebConfig implements WebMvcConfigurer {

    private final LoginInterceptor loginInterceptor;
    private final LoginUserArgumentResolver loginUserResolver;

    public WebConfig(LoginInterceptor loginInterceptor, LoginUserArgumentResolver loginUserResolver) {
        this.loginInterceptor = loginInterceptor;
        this.loginUserResolver = loginUserResolver;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // /api/** 로그인 세션 검사
        // 제외: 로그인 시작·콜백·가입·약관 동의, 로그아웃, 약관 조회, 개발용 경로
        // - /** 는 0개 이상 경로 → /api/auth/signup 자체도 포함
        registry.addInterceptor(loginInterceptor)
                .addPathPatterns("/api/**")
                .excludePathPatterns(
                        "/api/auth/oauth/**",
                        "/api/auth/signup/**",
                        "/api/auth/logout",
                        "/api/terms/**",
                        "/api/dev/**");
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        // @LoginUser UUID 인자에 인증된 사용자 ID 주입
        resolvers.add(loginUserResolver);
    }
}
