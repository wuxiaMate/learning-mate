package com.wuxiamate.user.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.wuxiamate.user.entity.User;

/**
 * users 테이블 접근 (DAO 역할)
 * - save, findById, findAll, delete 등은 JpaRepository 기본 제공
 */
public interface UserRepository extends JpaRepository<User, UUID> {
	boolean existsByNickname(String nickname);
	Optional<User> findByNickname(String nickname);

	/**
	 * 대소문자 무시 무호 존재 여부 (Hwa = hwa)
	 * - DB 유니크 인덱스 uk_users_nickname_lower(lower(nickname))와 같은 기준으로 비교
	 * - existsByNickname은 글자가 정확히 같을 때만 찾아 중복 판단에 쓰지 않음
	 */
	@Query("select count(u) > 0 from User u where lower(u.nickname) = lower(:nickname)")
	boolean existsByNicknameLower(@Param("nickname") String nickname);
}
