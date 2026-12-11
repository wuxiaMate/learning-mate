# PlanDao.java

계획 이동 대상, 다음 계획, 이동 갱신 매퍼를 선언한다. [원본 파일](../../../backend/src/main/java/com/wuxiamate/plan/dao/PlanDao.java)

```java
package com.wuxiamate.plan.dao;
public interface PlanDao {

// ... 기존 구현 생략

// 추가 또는 수정

	/** 1. 조회 구간과 겹치는 사용자 계획을 시작 시각순으로 조회 */
	List<Plan> findRange(@Param("userId") UUID userId, @Param("from") Instant from, @Param("to") Instant to);

	Optional<Plan> findNextUntrained(@Param("userId") UUID userId, @Param("after") Instant after);

	List<Plan> findEndingAfter(@Param("userId") UUID userId, @Param("from") Instant from);

	int shiftAfterTraining(@Param("userId") UUID userId, @Param("id") UUID id,
			@Param("startsAt") Instant startsAt, @Param("endsAt") Instant endsAt,
			@Param("sessionId") UUID sessionId, @Param("now") Instant now);

	/** 1. 반복 수정 범위의 원래 날짜별 계획 조회 (숨긴 행 포함) */
	List<Plan> findOccurrences(@Param("userId") UUID userId, @Param("seriesId") UUID seriesId,
			@Param("from") LocalDate from);
```
