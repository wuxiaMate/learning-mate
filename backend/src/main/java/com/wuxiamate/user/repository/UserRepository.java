package com.wuxiamate.user.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.wuxiamate.user.entity.User;

import jakarta.persistence.LockModeType;

/**
 * users 테이블 접근 (DAO 역할)
 * - save, findById, findAll, delete 등은 JpaRepository 기본 제공
 */
public interface UserRepository extends JpaRepository<User, UUID> {

	// ------------------------------------------------------------
	// 1. 정확한 무호로 조회
	// ------------------------------------------------------------

	/**
	 * 지정한 무호의 존재 여부 조회
	 * 1. 입력한 무호와 정확히 일치하는 사용자가 있는지 조회
	 * 2. 일치하는 사용자가 있으면 true, 없으면 false 반환
	 */
	boolean existsByNickname(String nickname);

	/**
	 * 지정한 무호의 사용자 조회
	 * 1. 입력한 무호와 정확히 일치하는 사용자 조회
	 * 2. 일치하는 사용자가 없으면 빈 Optional 반환
	 */
	Optional<User> findByNickname(String nickname);

	// ------------------------------------------------------------
	// 2. 대소문자를 무시한 무호 중복 확인
	// ------------------------------------------------------------

	/**
	 * 가입할 무호가 이미 사용 중인지 조회
	 * 1. DB 유니크 인덱스와 같은 lower(nickname) 기준으로 전체 사용자의 무호 비교
	 * 2. 같은 무호가 있으면 true, 없으면 false 반환
	 */
	@Query("select count(u) > 0 from User u where lower(u.nickname) = lower(:nickname)")
	boolean existsByNicknameLower(@Param("nickname") String nickname);

	/**
	 * 변경할 무호를 다른 사용자가 쓰고 있는지 조회
	 * 1. 현재 사용자 ID를 제외한 사용자의 무호를 lower(nickname) 기준으로 비교
	 * 2. 같은 무호가 있으면 true, 없으면 false 반환
	 */
	@Query("""
			select count(u) > 0
			from User u
			where lower(u.nickname) = lower(:nickname)
			  and u.id <> :userId
			""")
	boolean existsByNicknameLowerExcludingUser(
			@Param("nickname") String nickname,
			@Param("userId") UUID userId);

	// ------------------------------------------------------------
	// 3. 사용자 단위 동시 변경 제어
	// ------------------------------------------------------------

	/**
	 * 변경 트랜잭션의 사용자 조회
	 * 1. 사용자 ID로 행을 조회하면서 쓰기 잠금 획득
	 * 2. 이후 같은 사용자의 변경 요청을 순서대로 처리 (대상이 없으면 빈 Optional 반환)
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select u from User u where u.id = :userId")
	Optional<User> findByIdForUpdate(@Param("userId") UUID userId);
}
