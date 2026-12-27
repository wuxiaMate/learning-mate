package com.wuxiamate.plan.dao;

import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 예전 일정표에서 만든 반복 계획 규칙의 정리 */
@Mapper
public interface PlanSeriesDao {

	/** 1. 계정 정리에서 날짜별 계획이 제거된 뒤 반복 규칙 제거 */
	void deleteAllOfUser(@Param("userId") UUID userId);
}
