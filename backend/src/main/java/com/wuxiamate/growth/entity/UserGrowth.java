package com.wuxiamate.growth.entity;

import java.time.Instant;
import java.util.UUID;

import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import com.wuxiamate.growth.enums.Realm;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 사용자 내공 잔액·경지 (user_growth, 사용자와 1:1)
 * - PK = user_id, 가입할 때 함께 생성
 * - 내공은 내공 원장 합계의 캐시 (불일치 시 원장 기준)
 * - version: 출관 두 건이 동시에 내공을 더해도 값이 꼬이지 않게 하는 낙관적 잠금
 *   - null이면 새 엔티티로 보고 INSERT, 저장 시 0부터 시작
 */
@Entity
@Table(name = "user_growth")
@EntityListeners(AuditingEntityListener.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserGrowth {

	@Id
	@Column(name = "user_id")
	private UUID userId;

	@Column(name = "inner_power", nullable = false)
	private long innerPower;

	@Enumerated(EnumType.STRING)
	@Column(name = "realm_code", nullable = false, length = 20)
	private Realm realm;

	@Version
	private Integer version;

	@LastModifiedDate
	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	private UserGrowth(UUID userId) {
		this.userId = userId;
		this.innerPower = 0;
		this.realm = Realm.SAMRYU;
	}

	/** 가입 시 성장 정보: 내공 0, 경지 삼류 */
	public static UserGrowth start(UUID userId) {
		return new UserGrowth(userId);
	}
}
