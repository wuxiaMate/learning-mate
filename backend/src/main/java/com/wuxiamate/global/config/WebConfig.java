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
// 생성자 제거하고 @RequiredArgsConstructor 하면 안되나??
public class WebConfig implements WebMvcConfigurer {

    private final LoginInterceptor loginInterceptor;
    private final LoginUserArgumentResolver loginUserResolver;

    public WebConfig(LoginInterceptor loginInterceptor, LoginUserArgumentResolver loginUserResolver) {
        this.loginInterceptor = loginInterceptor;
        this.loginUserResolver = loginUserResolver;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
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
        resolvers.add(loginUserResolver);
    }
}
