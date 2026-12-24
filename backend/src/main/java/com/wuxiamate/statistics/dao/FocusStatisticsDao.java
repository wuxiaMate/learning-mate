package com.wuxiamate.statistics.dao;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.wuxiamate.subject.enums.SubjectColor;

/** 종료 세션에서 확정 집중 구간을 읽는 조회 매퍼 */
@Mapper
public interface FocusStatisticsDao {

	/**
	 * 1. 로그인 사용자 소유의 종료 세션 중 조회 범위와 겹치는 집중 구간 조회
	 * 2. 연결된 과목의 이름과 색상 포함, 삭제되었거나 미지정인 과목은 빈 값 유지
	 */
	List<Segment> findFocusSegments(@Param("userId") UUID userId,
			@Param("from") Instant from, @Param("to") Instant to);

	/** UTC로 저장한 집중 구간의 양끝과 현재 과목 정보 */
	record Segment(Instant start, Instant end, UUID subjectId, String subjectName, SubjectColor colorKey) {
	}
}
