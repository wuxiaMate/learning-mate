package com.wuxiamate.subject.dao;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.wuxiamate.subject.dto.Subject;

@Mapper
public interface SubjectDao {

	/** 1. 사용자 과목을 이름으로 검색하고 저장 순서대로 조회 (검색어가 비면 전체 조회) */
	List<Subject> findOrdered(@Param("userId") UUID userId, @Param("query") String query);

	Optional<Subject> findByUserIdAndName(@Param("userId") UUID userId, @Param("name") String name);

	Optional<Subject> findByIdAndUserId(@Param("subjectId") UUID subjectId, @Param("userId") UUID userId);

	long countByUserId(@Param("userId") UUID userId);

	int nextSortOrder(@Param("userId") UUID userId);

	int insert(Subject subject);

	int update(@Param("subject") Subject subject, @Param("now") Instant now);

	int deleteByIdAndUserId(@Param("subjectId") UUID subjectId, @Param("userId") UUID userId);

	int deleteAllOfUser(@Param("userId") UUID userId);
}
