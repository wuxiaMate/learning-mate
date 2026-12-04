package com.wuxiamate.user.entity;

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

	private User(String nickname, Role role) {
		this.nickname = nickname;
		this.sect = Sect.HWASAN;
		this.role = role;
		this.status = Status.ACTIVE;
	}

	/** 신규 가입: 화산파, 일반 사용자, 활동 상태로 시작 */
	public static User signUp(String nickname) {
		return new User(nickname, Role.USER);
	}

	/** 개발용 슈퍼 계정, local 시드 전용 (운영 DB 미생성) */
	public static User devAdmin(String nickname) {
		return new User(nickname, Role.ADMIN);
	}
}
