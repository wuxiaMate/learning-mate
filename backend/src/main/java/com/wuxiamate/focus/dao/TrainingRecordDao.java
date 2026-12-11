package com.wuxiamate.focus.dao;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.wuxiamate.focus.dto.response.TrainingRecord;

@Mapper
public interface TrainingRecordDao {
	List<TrainingRecord.Day> summarize(@Param("userId") UUID userId, @Param("from") Instant from,
			@Param("to") Instant to);

	List<TrainingRecord> findOnDate(@Param("userId") UUID userId, @Param("from") Instant from,
			@Param("to") Instant to);
}
