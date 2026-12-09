package com.wuxiamate.subject.dao;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.wuxiamate.subject.entity.Subject;

@Mapper
public interface SubjectDao {

	List<Subject> findAllByUserIdOrderBySortOrderAscIdAsc(@Param("userId") UUID userId);

	Optional<Subject> findByUserIdAndName(@Param("userId") UUID userId, @Param("name") String name);

	Optional<Subject> findByIdAndUserId(@Param("subjectId") UUID subjectId, @Param("userId") UUID userId);

	long countByUserId(@Param("userId") UUID userId);

	int nextSortOrder(@Param("userId") UUID userId);

	int insert(Subject subject);

	int update(@Param("subject") Subject subject, @Param("now") Instant now);

	int deleteByIdAndUserId(@Param("subjectId") UUID subjectId, @Param("userId") UUID userId);

	int deleteAllOfUser(@Param("userId") UUID userId);
}
