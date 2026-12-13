# QuestController.java · FC-QT-100-005

[원본](../../../backend/src/main/java/com/wuxiamate/quest/controller/QuestController.java) · [작업 기록](../README.md)

로그인 회원과 검증된 기간 정보를 전달한다. 수령 재검증과 원장·내공 단일 지급 구현에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```java
package com.wuxiamate.quest.controller;

import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
// 수정 · 로그인 회원과 검증된 기간 정보를 전달한다
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.wuxiamate.global.annotation.LoginUser;
import com.wuxiamate.global.response.ApiResponse;
import com.wuxiamate.quest.dto.response.QuestBoard;
import com.wuxiamate.quest.service.QuestService;

import com.wuxiamate.quest.dto.request.ClaimRequest;
import com.wuxiamate.quest.dto.response.ClaimResult;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/quests")
@RequiredArgsConstructor
public class QuestController {
	private final QuestService service;

	@GetMapping
	public ApiResponse<QuestBoard> board(@LoginUser UUID userId) {
		return ApiResponse.ok(service.board(userId));
	}

	@PostMapping("/{code}/claim")
	public ApiResponse<ClaimResult> claim(@LoginUser UUID userId, @PathVariable String code,
			@Valid @RequestBody ClaimRequest request) {
		return ApiResponse.ok(service.claim(userId, code, request));
	}
}
```
