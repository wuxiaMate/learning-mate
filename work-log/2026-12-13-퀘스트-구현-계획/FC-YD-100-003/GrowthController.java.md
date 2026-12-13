# GrowthController.java · FC-YD-100-003

[원본](../../../backend/src/main/java/com/wuxiamate/growth/controller/GrowthController.java) · [작업 기록](../README.md)

로그인 사용자 성장 요약을 조회한다. 캐릭터에 회원별 잔액과 다음 경지 표시에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```java
// 추가 · 로그인 사용자 성장 요약을 조회한다
package com.wuxiamate.growth.controller;

import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.wuxiamate.global.annotation.LoginUser;
import com.wuxiamate.global.response.ApiResponse;
import com.wuxiamate.growth.service.GrowthService;

import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
public class GrowthController {
	private final GrowthService growth;

	@GetMapping("/api/growth")
	public ApiResponse<GrowthService.Summary> summary(@LoginUser UUID userId) {
		return ApiResponse.ok(growth.summary(userId));
	}
}
```
