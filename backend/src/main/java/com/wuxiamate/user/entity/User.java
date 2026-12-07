package com.wuxiamate.user.entity;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.UuidGenerator;
import org.springframework.data.annotation.LastModifiedDate;

import com.wuxiamate.global.entity.BaseTimeEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 서비스 사용자 (users)
 * - 비밀번호 미저장, 로그인 수단은 {@link SocialAccount}
 * - DB 제약으로 보장: 무호 2~12자, 대소문자 무시 중복 불가(uk_users_nickname_lower),
 *   탈퇴 상태·탈퇴 시각 짝(ck_users_withdrawn)
 */
@Entity
@Table(name = "users") // user는 PostgreSQL 예약어 → users
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // JPA용 기본 생성자, 외부 new User() 차단
public class User extends BaseTimeEntity {

	/** 소속 문파, 문파 추가 시 값만 추가 */
	public enum Sect { HWASAN }

	/** ADMIN: 개발용 슈퍼 계정 1개, 랭킹 제외 기준 */
	public enum Role { USER, ADMIN }

	/** WITHDRAWN: 탈퇴 신청 중 (30일 내 복구 가능) */
	public enum Status { ACTIVE, WITHDRAWN }

	/** 탈퇴 신청 후 복구 가능 기간, 지나면 계정과 모든 기록 정리 대상 */
	public static final Duration RECOVERY_PERIOD = Duration.ofDays(30);

	/** UUIDv7, 저장 전 앱에서 생성 (시간순 정렬, 주소 노출 시 가입자 수 비노출) */
	@Id
	@UuidGenerator(style = UuidGenerator.Style.VERSION_7)
	private UUID id;

	/** 무호(닉네임), 2~12자, 대소문자 무시 중복 불가 */
	@Column(nullable = false, length = 12)
	private String nickname;

	@Enumerated(EnumType.STRING)
	@Column(name = "sect_code", nullable = false, length = 20)
	private Sect sect;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private Role role;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 12)
	private Status status;

	/** 탈퇴 신청 시각, 30일 경과 판단 기준, 복구 시 NULL */
	@Column(name = "withdrawn_at")
	private Instant withdrawnAt;

	/** 마지막 변경 시각, 저장 시 JPA Auditing이 기록 (최초 저장 포함) */
	@LastModifiedDate
	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	private User(String nickname, Sect sect, Role role) {
		this.nickname = nickname;
		this.sect = sect;
		this.role = role;
		this.status = Status.ACTIVE;
	}

	/** 신규 가입: 고른 문파, 일반 사용자, 활동 상태로 시작 */
	public static User signUp(String nickname, Sect sect) {
		return new User(nickname, sect, Role.USER);
	}

	/** 개발용 슈퍼 계정, local 시드 전용 (운영 DB 미생성), 화산파 */
	public static User devAdmin(String nickname) {
		return new User(nickname, Sect.HWASAN, Role.ADMIN);
	}

	/**
	 * 탈퇴 신청
	 * - 상태 WITHDRAWN, 신청 시각 기록 (복구 기간 계산 기준)
	 * - 무호·소셜 계정은 그대로 둠 → 복구 시 같은 이름으로 돌아옴
	 */
	public void withdraw(Instant now) {
		this.status = Status.WITHDRAWN;
		this.withdrawnAt = now;
	}

	/** 탈퇴 신청 철회: 상태 ACTIVE, 신청 시각 비움 (DB ck_users_withdrawn 짝 유지) */
	public void restore() {
		this.status = Status.ACTIVE;
		this.withdrawnAt = null;
	}

	/** 탈퇴 신청 중이고 복구 기간(30일)이 아직 남았는지 */
	public boolean isRecoverable(Instant now) {
		return status == Status.WITHDRAWN && now.isBefore(recoverableUntil());
	}

	/** 복구 가능 마지막 시각 = 탈퇴 신청 시각 + 30일 (탈퇴 신청 중일 때만) */
	public Instant recoverableUntil() {
		return withdrawnAt == null ? null : withdrawnAt.plus(RECOVERY_PERIOD);
	}
}
