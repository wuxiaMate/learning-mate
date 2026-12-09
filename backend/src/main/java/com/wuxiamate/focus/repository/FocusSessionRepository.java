package com.wuxiamate.focus.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.wuxiamate.focus.entity.FocusSession;
import com.wuxiamate.focus.enums.SessionStatus;

public interface FocusSessionRepository extends JpaRepository<FocusSession, UUID> {
	Optional<FocusSession> findByUser_IdAndClientKey(UUID userId, UUID clientKey);

	boolean existsByUser_IdAndStatus(UUID userId, SessionStatus status);

	@Query("select coalesce(max(fs.roundNo), 0) from FocusSession fs where fs.user.id = :userId")
	int findLatestRoundNo(@Param("userId") UUID userId);
}
