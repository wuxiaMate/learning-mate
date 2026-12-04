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
 * 서비스 사용자 (00 ERD v0.6 4-1 users).
 * 비밀번호는 저장하지 않아요. 로그인 수단은 {@link SocialAccount}에 있어요.
 *
 * <p>테이블은 Flyway 마이그레이션(db/migration/V1__init.sql)이 만들어요. 무호 2~12자, 대소문자 무시 중복 불가(uk_users_nickname_lower),
 * 탈퇴 상태와 탈퇴 시각의 짝(ck_users_withdrawn)은 DB 제약이 지켜요.
 */
@Entity
@Table(name = "users") // user 는 PostgreSQL 예약어라 users 로 써요
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // JPA용 기본 생성자. 밖에서 new User() 못 하게 막아요
public class User extends BaseTimeEntity {

	/** 소속 문파 (ERD 5장 Sect). 문파가 늘면 값만 추가해요. */
	public enum Sect { HWASAN }

	/** ADMIN은 개발용 슈퍼 계정 하나뿐이에요. 랭킹에서 빼는 기준이기도 해요. */
	public enum Role { USER, ADMIN }

	/** WITHDRAWN = 탈퇴 신청 중 (30일 안에 복구 가능). */
	public enum Status { ACTIVE, WITHDRAWN }

	/** UUIDv7: 앞부분이 생성 시각이라 시간 순으로 쌓이고, 주소에 넣어도 가입자 수가 드러나지 않아요. 저장 전에 앱이 만들어요. */
	@Id
	@UuidGenerator(style = UuidGenerator.Style.VERSION_7)
	private UUID id;

	/** 무호(닉네임). 2~12자, 대소문자 무시 중복 불가. */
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

	/** 탈퇴 신청 시각. 30일 경과 판단 기준. 복구하면 NULL로 돌아가요. */
	@Column(name = "withdrawn_at")
	private Instant withdrawnAt;

	/** 마지막 정보 변경 시각. 저장할 때 JPA Auditing이 채워요 (처음 저장할 때도). */
	@LastModifiedDate
	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	private User(String nickname, Role role) {
		this.nickname = nickname;
		this.sect = Sect.HWASAN;
		this.role = role;
		this.status = Status.ACTIVE;
	}

	/** 처음 온 사용자를 가입시켜요. 문파는 화산파, 일반 사용자, 활동 상태로 시작해요. */
	public static User signUp(String nickname) {
		return new User(nickname, Role.USER);
	}

	/** 개발용 슈퍼 계정. local 시드에서만 만들어요. 운영 DB에는 만들지 않아요. */
	public static User devAdmin(String nickname) {
		return new User(nickname, Role.ADMIN);
	}
}
