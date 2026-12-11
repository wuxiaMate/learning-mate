# FocusSessionController.java

로그인 계정에 연결된 수동 출관 API를 열어요. [원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/controller/FocusSessionController.java)

```java
// 추가 또는 수정
package com.wuxiamate.focus.controller;
// … 기존 구현 생략

// 추가 또는 수정
import com.wuxiamate.focus.dto.request.EndFocusSessionRequest;
import com.wuxiamate.focus.dto.request.SessionEventsRequest;
import com.wuxiamate.focus.dto.request.StartFocusSessionRequest;
import com.wuxiamate.focus.dto.response.AutoEndedFocusSessionResponse;
import com.wuxiamate.focus.dto.response.EndFocusSessionResponse;
import com.wuxiamate.focus.dto.response.StartFocusSessionResponse;
// … 기존 구현 생략

// 추가 또는 수정
@RestController
@RequestMapping("/api/sessions")
@RequiredArgsConstructor
public class FocusSessionController {
	private final FocusSessionService focusSessionService;
	private final SessionEventService sessionEventService;
	private final SessionEndService sessionEndService;

	@PostMapping(value = "/{sessionId}/end", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ApiResponse<EndFocusSessionResponse> end(@LoginUser UUID userId, @PathVariable("sessionId") UUID sessionId,
			@Valid @RequestBody EndFocusSessionRequest request) {
		return ApiResponse.ok(EndFocusSessionResponse.from(sessionEndService.end(userId, sessionId, request)));
	}
// … 기존 구현 생략
```
