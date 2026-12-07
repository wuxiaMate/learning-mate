package com.wuxiamate.user.entity;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import org.hibernate.annotations.UuidGenerator;
import org.springframework.data.annotation.LastModifiedDate;

import com.wuxiamate.global.entity.BaseTimeEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 하루 목표 순공 이력 (user_daily_goals)
 * - 목표를 바꾼 날마다 1행, 어느 날의 목표 = effective_from ≤ 그날 중 가장 늦은 행
 * - 가입할 때 기본 120분으로 가입일(한국 날짜) 행 생성
 * - goal_minutes는 DB에서 SMALLINT, 60~1440분 (CHECK)
 */
@Entity
@Table(name = "user_daily_goals")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserDailyGoal extends BaseTimeEntity {

	public static final short DEFAULT_MINUTES = 120;

	@Id
	@UuidGenerator(style = UuidGenerator.Style.VERSION_7)
	private UUID id;

	@Column(name = "user_id", nullable = false)
	private UUID userId;

	@Column(name = "goal_minutes", nullable = false)
	private short goalMinutes;

	@Column(name = "effective_from", nullable = false)
	private LocalDate effectiveFrom;

	@LastModifiedDate
	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	private UserDailyGoal(UUID userId, short goalMinutes, LocalDate effectiveFrom) {
		this.userId = userId;
		this.goalMinutes = goalMinutes;
		this.effectiveFrom = effectiveFrom;
	}

	/** 가입 시 기본 목표: 120분, 가입일부터 적용 */
	public static UserDailyGoal initial(UUID userId, LocalDate today) {
		return new UserDailyGoal(userId, DEFAULT_MINUTES, today);
	}
}
