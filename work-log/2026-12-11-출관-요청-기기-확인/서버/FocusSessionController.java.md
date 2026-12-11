# FocusSessionController.java

일반 출관과 같은 계정의 다른 기기 출관에 서로 다른 주소를 연결한다. [원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/controller/FocusSessionController.java)

```java
package com.wuxiamate.focus.controller;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import com.wuxiamate.focus.service.SessionEventService.Result;
import com.wuxiamate.global.annotation.LoginUser;
import com.wuxiamate.global.response.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
public class FocusSessionController {

// ... 기존 구현 생략
// 수정
	@PostMapping(value = "/{sessionId}/end", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ApiResponse<EndFocusSessionResponse> end(@LoginUser UUID userId, @PathVariable("sessionId") UUID sessionId,
			@Valid @RequestBody EndFocusSessionRequest request) {
		return ApiResponse.ok(EndFocusSessionResponse.from(sessionEndService.end(userId, sessionId, request)));
	}

	@PostMapping(value = "/{sessionId}/end-from-other-device", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ApiResponse<EndFocusSessionResponse> endFromOtherDevice(@LoginUser UUID userId,
			@PathVariable("sessionId") UUID sessionId, @Valid @RequestBody EndFocusSessionFromOtherDeviceRequest request) {
		return ApiResponse.ok(EndFocusSessionResponse.from(
				sessionEndService.endFromOtherDevice(userId, sessionId, request.clientDeviceId())));
	}
// ... 기존 구현 생략
```
