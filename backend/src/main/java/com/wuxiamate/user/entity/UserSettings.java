package com.wuxiamate.user.entity;

import java.time.Instant;
import java.util.UUID;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 사용자 설정 (user_settings, 사용자와 1:1)
 * - PK = user_id, 가입할 때 기본값으로 함께 생성
 * - training_setup(마지막 수련 환경 JSON)은 아직 매핑하지 않음 → INSERT 시 DB 기본값 {} 사용
 *   - 수련 준비 기능에서 필드 추가 예정
 * - version: 두 탭 동시 저장 방지용 버전, 0부터 시작
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserSettings {

	private UUID userId;

	private int version;

	private Instant updatedAt;

	private UserSettings(UUID userId, Instant now) {
		this.updatedAt = now;
		this.userId = userId;
	}

	/** 가입 시 기본 설정 */
	public static UserSettings defaults(UUID userId, Instant now) {
		return new UserSettings(userId, now);
	}
}
