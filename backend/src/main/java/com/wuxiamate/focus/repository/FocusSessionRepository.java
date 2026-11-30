package com.wuxiamate.focus.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.wuxiamate.focus.entity.FocusSession;
import com.wuxiamate.focus.enums.SessionStatus;

public interface FocusSessionRepository extends JpaRepository<FocusSession, Long>{
	boolean existsByUser_IdAndStatus(Long userId, SessionStatus status);
}
