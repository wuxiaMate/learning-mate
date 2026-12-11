# FocusSessionController.java

일반 출관과 다른 기기 출관 모두 서비스가 확정한 보상까지 응답에 담는다. [원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/controller/FocusSessionController.java)

```java
package com.wuxiamate.focus.controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.wuxiamate.focus.dto.response.EndFocusSessionResponse;
import com.wuxiamate.focus.service.SessionEndService;
import com.wuxiamate.global.response.ApiResponse;
@RestController
@RequestMapping("/api/sessions")
@RequiredArgsConstructor
public class FocusSessionController {

// ... 기존 구현 생략
// 수정
	@PostMapping(value = "/{sessionId}/end", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ApiResponse<EndFocusSessionResponse> end(@LoginUser UUID userId, @PathVariable("sessionId") UUID sessionId,
			@Valid @RequestBody EndFocusSessionRequest request) {
		return ApiResponse.ok(sessionEndService.end(userId, sessionId, request));
	}

	@PostMapping(value = "/{sessionId}/end-from-other-device", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ApiResponse<EndFocusSessionResponse> endFromOtherDevice(@LoginUser UUID userId,
			@PathVariable("sessionId") UUID sessionId, @Valid @RequestBody EndFocusSessionFromOtherDeviceRequest request) {
		return ApiResponse.ok(sessionEndService.endFromOtherDevice(userId, sessionId, request.clientDeviceId()));
	}
// ... 기존 구현 생략
```
