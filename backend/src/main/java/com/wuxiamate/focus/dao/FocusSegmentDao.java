package com.wuxiamate.focus.dao;

import java.util.List;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.wuxiamate.focus.calculator.SessionTimeCalculator.Segment;

@Mapper
public interface FocusSegmentDao {
	record Row(UUID id, int seq, Segment segment) {
	}

	void deleteBySessionId(@Param("sessionId") UUID sessionId);

	void insertAll(@Param("sessionId") UUID sessionId, @Param("rows") List<Row> rows);
}
