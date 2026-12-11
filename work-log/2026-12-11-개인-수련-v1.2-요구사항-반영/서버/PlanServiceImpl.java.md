# PlanServiceImpl.java

다음 미수련 계획을 일정 DTO로 조회한다. [원본 파일](../../../backend/src/main/java/com/wuxiamate/plan/service/PlanServiceImpl.java)

```java
package com.wuxiamate.plan.service;
public class PlanServiceImpl implements PlanService {

// ... 기존 구현 생략

// 추가 또는 수정
	private final SubjectService subjectService;
	private final ExamDao examDao;
	private final AppTime appTime;

	@Override
	public PlanResponse next(UUID userId, Instant after) {
		return planDao.findNextUntrained(userId, after).map(PlanResponse::from).orElse(null);
	}

	// ------------------------------------------------------------
	// 1. 편집용 계획 조회
	// ------------------------------------------------------------
```
