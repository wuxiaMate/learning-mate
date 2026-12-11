# FocusSessionController.java

자동 종료 복구 응답에 소유 계정의 서버 보상 판정을 넣는다. [원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/controller/FocusSessionController.java)

```java
// 추가 또는 수정
import com.wuxiamate.focus.service.SessionEventService;
import com.wuxiamate.focus.service.SessionEventService.Result;
import com.wuxiamate.global.annotation.LoginUser;
import com.wuxiamate.global.response.ApiResponse;
import com.wuxiamate.growth.service.SessionRewardService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

// ... 기존 구현 생략

// 추가 또는 수정
public class FocusSessionController {
	private final FocusSessionService focusSessionService;
	private final SessionEventService sessionEventService;
	private final SessionEndService sessionEndService;
	private final SessionRewardService sessionRewardService;

	@PostMapping(value = "/{sessionId}/end", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ApiResponse<EndFocusSessionResponse> end(@LoginUser UUID userId, @PathVariable("sessionId") UUID sessionId,
			@Valid @RequestBody EndFocusSessionRequest request) {

// ... 기존 구현 생략

// 추가 또는 수정

	@GetMapping("/{sessionId}/recovery-result")
	public ApiResponse<AutoEndedFocusSessionResponse> recoveryResult(
			@LoginUser UUID userId, @PathVariable("sessionId") UUID sessionId) {
		var session = focusSessionService.autoEnded(userId, sessionId);
		return ApiResponse.ok(AutoEndedFocusSessionResponse.from(session,
				sessionRewardService.find(userId, sessionId).orElse(null)));
	}

	@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<ApiResponse<StartFocusSessionResponse>> start(
```
