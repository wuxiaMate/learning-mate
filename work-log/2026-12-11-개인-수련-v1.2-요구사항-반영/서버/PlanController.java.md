# PlanController.java

인증 사용자에게 종료 시각 이후의 다음 미수련 계획을 반환한다. [원본 파일](../../../backend/src/main/java/com/wuxiamate/plan/controller/PlanController.java)

```java
// 추가 또는 수정
package com.wuxiamate.plan.controller;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

// ... 기존 구현 생략

// 추가 또는 수정
public class PlanController {

	private final PlanService planService;

	@GetMapping("/next")
	public ApiResponse<PlanResponse> next(@LoginUser UUID userId,
			@RequestParam @DateTimeFormat(iso = ISO.DATE_TIME) Instant after) {
		return ApiResponse.ok(planService.next(userId, after));
	}

	// ------------------------------------------------------------
	// 1. 편집에 필요한 날짜별 계획과 일반 계획 변경
	// ------------------------------------------------------------
```
