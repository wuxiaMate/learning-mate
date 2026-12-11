# PlanService.java

다음 계획 조회 계약을 추가한다. [원본 파일](../../../backend/src/main/java/com/wuxiamate/plan/service/PlanService.java)

```java
package com.wuxiamate.plan.service;
public interface PlanService {

// ... 기존 구현 생략

// 추가 또는 수정
package com.wuxiamate.plan.service;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

// ... 기존 구현 생략

// 추가 또는 수정

	/** 1. 편집할 소유 계획 한 건 조회 */
	PlanResponse get(UUID userId, UUID id);

	PlanResponse next(UUID userId, Instant after);

	/** 1. 일정 겹침 검사 후 일반 계획 등록 */
	PlanResponse create(UUID userId, PlanSaveRequest body);

	/** 1. 버전과 일정 확인 후 계획 한 건 수정 또는 반복에서 분리 */
```
