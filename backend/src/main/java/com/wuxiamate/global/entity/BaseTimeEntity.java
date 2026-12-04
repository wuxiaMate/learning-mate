package com.wuxiamate.global.entity;

import java.time.Instant;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import jakarta.persistence.Column;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;

/**
 * 공통 created_at 관리용 부모 클래스
 * - 상속한 엔티티에 created_at 매핑 (이 클래스 자체는 테이블 아님)
 * - 시각 타입: {@link Instant}(UTC 기준 시점), DB 컬럼은 TIMESTAMPTZ
 */
@Getter
@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
public abstract class BaseTimeEntity {

	@CreatedDate
	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;
}
