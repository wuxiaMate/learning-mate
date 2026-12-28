package com.wuxiamate.focus.dao;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.wuxiamate.focus.dto.request.EditTrainingRecordRequest;
import com.wuxiamate.focus.dto.response.TrainingRecord;

@Mapper
public interface TrainingRecordDao {
	TrainingRecord findOne(@Param("userId") UUID userId, @Param("id") UUID id);

	void edit(@Param("userId") UUID userId, @Param("id") UUID id,
			@Param("request") EditTrainingRecordRequest request, @Param("now") Instant now);

	List<TrainingRecord.Segment> findSegments(@Param("id") UUID id);

	List<TrainingRecord.Event> findEvents(@Param("id") UUID id);

	List<TrainingRecord> findOnDate(@Param("userId") UUID userId, @Param("from") Instant from,
			@Param("to") Instant to);
}
