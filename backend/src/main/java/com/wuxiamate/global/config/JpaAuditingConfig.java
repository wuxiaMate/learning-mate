package com.wuxiamate.global.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/**
 * {@code @CreatedDate}·{@code @LastModifiedDate} 필드 저장 시 자동 기록
 * - BackendApplication과 분리한 이유: @WebMvcTest에서 JPA 설정 없음 오류 방지
 */
@Configuration
@EnableJpaAuditing
public class JpaAuditingConfig {
}
