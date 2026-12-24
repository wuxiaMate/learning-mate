package com.wuxiamate.user.dto;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import com.wuxiamate.global.dto.BaseTimeEntity;
import com.wuxiamate.global.persistence.UuidV7;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 서비스 사용자 (users)
 * - 비밀번호 미저장, 로그인 수단은 {@link SocialAccount}
 * - 사용자 ID는 생성 시 시간순으로 정렬 가능한 UUIDv7로 생성
 * - DB 제약으로 보장: 무호 2~12자, 대소문자 무시 중복 불가(uk_users_nickname_lower),
 *   탈퇴 상태·탈퇴 시각 짝(ck_users_withdrawn)
 * - 탈퇴 신청 시각으로 30일 복구 기간 계산, 복구 시 신청 시각 초기화
 * - 최초 저장 및 수정 시각은 SQL에 명시적으로 전달
 */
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

	private UUID id;

	private String nickname;

	private Sect sect;

	/** 직업 입력 이전에 가입한 회원은 null, 다음 접속 때 입력 */
	private Occupation occupation;

	private Role role;

	private Status status;

	private Instant withdrawnAt;

	private Instant updatedAt;

	// ------------------------------------------------------------
	// 1. 사용자 생성
	// ------------------------------------------------------------

	/**
	 * 새 사용자 초기화
	 * 1. 무호, 소속 문파, 직업, 권한 저장
	 * 2. 활성 상태로 초기화
	 */
	private User(String nickname, Sect sect, Occupation occupation, Role role, Instant now) {
		super(now);
		this.id = UuidV7.next();
		this.updatedAt = now;
		this.nickname = nickname;
		this.sect = sect;
		this.occupation = occupation;
		this.role = role;
		this.status = Status.ACTIVE;
	}

	/**
	 * 신규 가입 사용자 생성
	 * 1. 선택한 무호·문파·직업으로 일반 사용자 생성
	 */
	public static User signUp(String nickname, Sect sect, Occupation occupation, Instant now) {
		return new User(nickname, sect, occupation, Role.USER, now);
	}

	/**
	 * 로컬 개발용 관리자 생성
	 * 1. 지정한 무호와 화산파 소속으로 관리자 생성
	 */
	public static User devAdmin(String nickname, Instant now) {
		return new User(nickname, Sect.HWASAN, Occupation.OTHER, Role.ADMIN, now);
	}

	// ------------------------------------------------------------
	// 2. 무호·직업 변경
	// ------------------------------------------------------------

	/**
	 * 사용자 무호 변경
	 * 1. 검증된 새 무호를 엔티티에 반영
	 */
	public void changeNickname(String nickname) {
		this.nickname = nickname;
	}

	/**
	 * 사용자 직업 입력 또는 변경
	 * 1. 선택한 직업을 엔티티에 반영
	 */
	public void changeOccupation(Occupation occupation) {
		this.occupation = occupation;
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
