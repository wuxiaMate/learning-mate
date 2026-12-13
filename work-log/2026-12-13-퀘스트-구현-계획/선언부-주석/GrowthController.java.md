# GrowthController.java · 선언부-주석

[원본](../../../backend/src/main/java/com/wuxiamate/growth/controller/GrowthController.java) · [작업 기록](../README.md)

로그인 회원의 성장 상태 조회 역할을 선언에 명시했다. 퀘스트와 수련록·성장 연동 흐름의 선언부 주석 정리에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```java
package com.wuxiamate.growth.controller;

import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.wuxiamate.global.annotation.LoginUser;
import com.wuxiamate.global.response.ApiResponse;
import com.wuxiamate.growth.service.GrowthService;

import lombok.RequiredArgsConstructor;

// 수정 · 로그인 회원의 성장 상태 조회 역할을 선언에 명시했다
/** 로그인 회원의 성장 상태 조회 */
@RestController
@RequiredArgsConstructor
public class GrowthController {
	private final GrowthService growthService;

	/** 1. 로그인 회원의 잔액과 당일 지급 합계 조회, 미인증 시 UNAUTHENTICATED */
	@GetMapping("/api/growth")
	public ApiResponse<GrowthService.Summary> summary(@LoginUser UUID userId) {
		return ApiResponse.ok(growthService.summary(userId));
	}
}
```
