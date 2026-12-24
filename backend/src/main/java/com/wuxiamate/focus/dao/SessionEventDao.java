package com.wuxiamate.focus.dao;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.wuxiamate.focus.dto.SessionEvent;

@Mapper
public interface SessionEventDao {

	List<SessionEvent> findAllBySessionIdOrderBySeqAsc(@Param("sessionId") UUID sessionId);

	Optional<SessionEvent> findLatest(@Param("sessionId") UUID sessionId);

	List<UUID> findExistingIds(@Param("sessionId") UUID sessionId, @Param("eventIds") List<UUID> eventIds);

	int insert(SessionEvent event);
}
