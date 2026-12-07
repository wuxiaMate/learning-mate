package com.wuxiamate.user.entity;

import java.time.Instant;
import java.util.UUID;

import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 사용자 설정 (user_settings, 사용자와 1:1)
 * - PK = user_id, 가입할 때 기본값으로 함께 생성
 * - training_setup(마지막 수련 환경 JSONB)은 아직 매핑하지 않음 → INSERT 시 DB 기본값 {} 사용
 *   - 수련 준비 기능에서 필드 추가 예정
 * - version: 두 탭 동시 저장 방지용 낙관적 잠금, null이면 새 엔티티로 보고 INSERT
 */
@Entity
@Table(name = "user_settings")
@EntityListeners(AuditingEntityListener.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserSettings {

	@Id
	@Column(name = "user_id")
	private UUID userId;

	@Version
	private Integer version;

	@LastModifiedDate
	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	private UserSettings(UUID userId) {
		this.userId = userId;
	}

	/** 가입 시 기본 설정 */
	public static UserSettings defaults(UUID userId) {
		return new UserSettings(userId);
	}
}
