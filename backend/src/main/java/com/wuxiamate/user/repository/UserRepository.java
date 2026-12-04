package com.wuxiamate.user.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.wuxiamate.user.entity.User;

/**
 * users 테이블 접근 (기존 DAO 역할).
 * save, findById, findAll, delete 등은 JpaRepository 가 이미 만들어 줘요.
 */
public interface UserRepository extends JpaRepository<User, UUID> {
	boolean existsByNickname(String nickname);
	Optional<User> findByNickname(String nickname);
}
