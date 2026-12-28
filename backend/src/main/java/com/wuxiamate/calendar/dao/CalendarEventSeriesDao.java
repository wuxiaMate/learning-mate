package com.wuxiamate.calendar.dao;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.wuxiamate.calendar.enums.EventRepeatType;

/** 반복 일정 규칙의 변경 */
@Mapper
public interface CalendarEventSeriesDao {

	/** 1. 반복 규칙 저장 */
	void insert(@Param("userId") UUID userId, @Param("id") UUID id, @Param("repeatType") EventRepeatType repeatType,
			@Param("weekdaysJson") String weekdaysJson, @Param("endsOn") LocalDate endsOn, @Param("now") Instant now);

	/** 1. 앞부분만 남은 반복의 마지막 날짜 변경 */
	void updateEndsOn(@Param("userId") UUID userId, @Param("id") UUID id, @Param("endsOn") LocalDate endsOn,
			@Param("now") Instant now);

	/** 1. 남은 일정이 없는 반복 규칙 제거 */
	void deleteIfEmpty(@Param("userId") UUID userId, @Param("id") UUID id);

	/** 1. 계정 정리에서 일정이 제거된 뒤 반복 규칙 제거 */
	void deleteAllOfUser(@Param("userId") UUID userId);
}
