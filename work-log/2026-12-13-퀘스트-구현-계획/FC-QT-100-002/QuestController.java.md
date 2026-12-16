# QuestController.java · FC-QT-100-002

[원본](../../../backend/src/main/java/com/wuxiamate/quest/controller/QuestController.java) · [작업 기록](../README.md)

세션의 사용자만 조회한다. 로그인 회원의 일일 퀘스트 4개와 수령 상태 조회에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```java
// 추가 · 세션의 사용자만 조회한다
package com.wuxiamate.quest.controller;

import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.wuxiamate.global.annotation.LoginUser;
import com.wuxiamate.global.response.ApiResponse;
import com.wuxiamate.quest.dto.response.QuestBoard;
import com.wuxiamate.quest.service.QuestService;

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
}
```
