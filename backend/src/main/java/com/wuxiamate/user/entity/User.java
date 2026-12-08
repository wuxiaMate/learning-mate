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
 * - 사용자 ID는 저장 시 시간순으로 정렬 가능한 UUIDv7로 생성
 * - DB 제약으로 보장: 무호 2~12자, 대소문자 무시 중복 불가(uk_users_nickname_lower),
 *   탈퇴 상태·탈퇴 시각 짝(ck_users_withdrawn)
 * - 탈퇴 신청 시각으로 30일 복구 기간 계산, 복구 시 신청 시각 초기화
 * - 마지막 변경 시각은 최초 저장 및 수정 시 JPA Auditing으로 기록
 */
@Entity
@Table(name = "users")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User extends BaseTimeEntity {

	/** 소속 문파, 문파 추가 시 값만 추가 */
	public enum Sect { HWASAN }

	/** ADMIN: 개발용 슈퍼 계정 1개, 랭킹 제외 기준 */
	public enum Role { USER, ADMIN }

	/** WITHDRAWN: 탈퇴 신청 중 (30일 내 복구 가능) */
	public enum Status { ACTIVE, WITHDRAWN }

	public static final Duration RECOVERY_PERIOD = Duration.ofDays(30);

	@Id
	@UuidGenerator(style = UuidGenerator.Style.VERSION_7)
	private UUID id;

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

	@Column(name = "withdrawn_at")
	private Instant withdrawnAt;

	@LastModifiedDate
	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	// ------------------------------------------------------------
	// 1. 사용자 생성
	// ------------------------------------------------------------

	/**
	 * 새 사용자 초기화
	 * 1. 무호, 소속 문파, 권한 저장
	 * 2. 활성 상태로 초기화
	 */
	private User(String nickname, Sect sect, Role role) {
		this.nickname = nickname;
		this.sect = sect;
		this.role = role;
		this.status = Status.ACTIVE;
	}

	/**
	 * 신규 가입 사용자 생성
	 * 1. 선택한 무호와 문파로 일반 사용자 생성
	 */
	public static User signUp(String nickname, Sect sect) {
		return new User(nickname, sect, Role.USER);
	}

	/**
	 * 로컬 개발용 관리자 생성
	 * 1. 지정한 무호와 화산파 소속으로 관리자 생성
	 */
	public static User devAdmin(String nickname) {
		return new User(nickname, Sect.HWASAN, Role.ADMIN);
	}

	// ------------------------------------------------------------
	// 2. 무호 변경
	// ------------------------------------------------------------

	/**
	 * 사용자 무호 변경
	 * 1. 검증된 새 무호를 엔티티에 반영
	 */
	public void changeNickname(String nickname) {
		this.nickname = nickname;
	}

	// ------------------------------------------------------------
	// 3. 탈퇴 신청 및 복구
	// ------------------------------------------------------------

	/**
	 * 탈퇴 신청
	 * 1. 사용자 상태를 WITHDRAWN으로 변경
	 * 2. 복구 기간 계산에 사용할 탈퇴 신청 시각 기록
	 */
	public void withdraw(Instant now) {
		this.status = Status.WITHDRAWN;
		this.withdrawnAt = now;
	}

	/**
	 * 탈퇴 신청 철회
	 * 1. 사용자 상태를 ACTIVE로 변경
	 * 2. 탈퇴 신청 시각 초기화
	 */
	public void restore() {
		this.status = Status.ACTIVE;
		this.withdrawnAt = null;
	}

	/**
	 * 탈퇴 신청 계정의 복구 가능 여부 확인
	 * 1. 탈퇴 신청 상태가 아니면 false 반환
	 * 2. 현재 시각이 복구 만료 시각보다 앞서면 true, 만료되었으면 false 반환
	 */
	public boolean isRecoverable(Instant now) {
		return status == Status.WITHDRAWN && now.isBefore(recoverableUntil());
	}

	/**
	 * 계정 복구 만료 시각 계산
	 * 1. 탈퇴 신청 시각이 없으면 null 반환
	 * 2. 신청 시각에 복구 기간 30일을 더해 반환
	 */
	public Instant recoverableUntil() {
		return withdrawnAt == null ? null : withdrawnAt.plus(RECOVERY_PERIOD);
	}
}
