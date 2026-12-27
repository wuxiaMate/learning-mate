package com.wuxiamate.calendar.dao;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.wuxiamate.calendar.dto.CalendarEvent;
import com.wuxiamate.calendar.dto.CalendarEventWrite;

/** 달력 일정의 조회와 변경 */
@Mapper
public interface CalendarEventDao {

	/** 1. 소유한 일정 한 건을 반복 규칙과 함께 조회 */
	Optional<CalendarEvent> findById(@Param("userId") UUID userId, @Param("id") UUID id);

	/** 1. 조회 구간과 겹치는 일정을 시작 시각순으로 조회, 시작이 같으면 긴 일정 먼저 */
	List<CalendarEvent> findRange(@Param("userId") UUID userId, @Param("from") Instant from, @Param("to") Instant to);

	/** 1. 같은 반복에서 기준 날짜부터의 일정 조회 */
	List<CalendarEvent> findFollowing(@Param("userId") UUID userId, @Param("seriesId") UUID seriesId,
			@Param("from") LocalDate from);

	/** 1. 일정 목록 저장 */
	void insertAll(@Param("userId") UUID userId, @Param("events") List<CalendarEventWrite> events,
			@Param("now") Instant now);

	/** 1. 조회 버전이 맞는 일정 갱신 및 버전 증가 */
	int update(@Param("userId") UUID userId, @Param("event") CalendarEventWrite event,
			@Param("detached") boolean detached, @Param("version") int version, @Param("now") Instant now);

	/** 1. 따로 고친 일정을 새 반복으로 이동 */
	void moveToSeries(@Param("userId") UUID userId, @Param("ids") List<UUID> ids, @Param("seriesId") UUID seriesId);

	/** 1. 지정한 일정 삭제 */
	int deleteAll(@Param("userId") UUID userId, @Param("ids") List<UUID> ids);

	/** 1. 계정 정리 시 소유 일정 제거 */
	void deleteAllOfUser(@Param("userId") UUID userId);
}
