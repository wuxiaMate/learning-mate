package com.wuxiamate.focus.dao;

import java.util.List;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.wuxiamate.focus.entity.SessionEvent;

@Mapper
public interface SessionEventDao {

	List<SessionEvent> findAllBySessionIdOrderBySeqAsc(@Param("sessionId") UUID sessionId);

	int insert(SessionEvent event);
}
