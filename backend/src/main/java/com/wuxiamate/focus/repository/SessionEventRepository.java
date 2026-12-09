package com.wuxiamate.focus.repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.wuxiamate.focus.entity.SessionEvent;

public interface SessionEventRepository extends JpaRepository<SessionEvent, UUID> {
}
