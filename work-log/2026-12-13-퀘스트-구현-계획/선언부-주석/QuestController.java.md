# QuestController.java · 선언부-주석

[원본](../../../backend/src/main/java/com/wuxiamate/quest/controller/QuestController.java) · [작업 기록](../README.md)

로그인 회원의 퀘스트 조회와 보상 수령 요청 처리 역할을 선언에 명시했다. 퀘스트와 수련록·성장 연동 흐름의 선언부 주석 정리에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```java
package com.wuxiamate.quest.controller;

import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.wuxiamate.global.annotation.LoginUser;
// 수정 · 로그인 회원의 퀘스트 조회와 보상 수령 요청 처리 역할을 선언에 명시했다
import com.wuxiamate.global.response.ApiResponse;
import com.wuxiamate.quest.dto.request.ClaimRequest;
import com.wuxiamate.quest.dto.response.ClaimResult;
import com.wuxiamate.quest.dto.response.QuestBoard;
import com.wuxiamate.quest.service.QuestService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

/** 로그인 회원의 퀘스트 조회와 보상 수령 요청 처리 */
@RestController
@RequestMapping("/api/quests")
@RequiredArgsConstructor
public class QuestController {
	private final QuestService questService;

	// ------------------------------------------------------------
	// 1. 조회와 수령
	// ------------------------------------------------------------

	/** 1. 로그인 식별자로 회원의 두 기간 과제 조회, 미인증 시 UNAUTHENTICATED */
	@GetMapping
	public ApiResponse<QuestBoard> board(@LoginUser UUID userId) {
		return ApiResponse.ok(questService.board(userId));
	}

	/**
	 * 1. 기간·버전 요청 검증, 누락 시 VALIDATION_FAILED
	 * 2. 로그인 회원과 코드로 수령 처리 후 확정 지급 결과 반환
	 */
	@PostMapping("/{code}/claim")
	public ApiResponse<ClaimResult> claim(@LoginUser UUID userId, @PathVariable String code,
			@Valid @RequestBody ClaimRequest request) {
		return ApiResponse.ok(questService.claim(userId, code, request));
	}
}
```
