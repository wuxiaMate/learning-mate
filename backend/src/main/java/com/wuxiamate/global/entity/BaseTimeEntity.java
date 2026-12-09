package com.wuxiamate.global.entity;

import java.time.Instant;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 생성 시각을 보관하는 엔티티의 공통 부모 클래스
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public abstract class BaseTimeEntity {

	private Instant createdAt;

	protected BaseTimeEntity(Instant createdAt) {
		this.createdAt = createdAt;
	}
}
