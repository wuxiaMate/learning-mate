package com.wuxiamate.user.entity;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.wuxiamate.global.entity.BaseTimeEntity;
import com.wuxiamate.global.persistence.UuidV7;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 하루 목표 순공 이력 (user_daily_goals)
 * - 목표를 바꾼 날마다 1행, 어느 날의 목표 = effective_from ≤ 그날 중 가장 늦은 행
 * - 가입할 때 기본 120분으로 가입일(한국 날짜) 행 생성
 * - goal_minutes는 DB에서 SMALLINT, 60~1440분 (CHECK)
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserDailyGoal extends BaseTimeEntity {

	public static final short DEFAULT_MINUTES = 120;

	private UUID id;

	private UUID userId;

	private short goalMinutes;

	private LocalDate effectiveFrom;

	private Instant updatedAt;

	private UserDailyGoal(UUID userId, short goalMinutes, LocalDate effectiveFrom, Instant now) {
		super(now);
		this.id = UuidV7.next();
		this.updatedAt = now;
		this.userId = userId;
		this.goalMinutes = goalMinutes;
		this.effectiveFrom = effectiveFrom;
	}

	/** 가입 시 기본 목표: 120분, 가입일부터 적용 */
	public static UserDailyGoal initial(UUID userId, LocalDate today, Instant now) {
		return forDay(userId, today, DEFAULT_MINUTES, now);
	}

	public static UserDailyGoal forDay(UUID userId, LocalDate day, short goalMinutes, Instant now) {
		return new UserDailyGoal(userId, goalMinutes, day, now);
	}
}
