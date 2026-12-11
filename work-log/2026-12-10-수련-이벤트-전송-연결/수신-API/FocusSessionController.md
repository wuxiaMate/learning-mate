# FocusSessionController.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/controller/FocusSessionController.java)

로그인한 사용자와 세션 UUID로 이벤트 묶음을 받아 저장 결과를 반환한다.

```java
// 수정
import com.wuxiamate.focus.dto.request.SessionEventsRequest;
import com.wuxiamate.focus.dto.request.StartFocusSessionRequest;
import com.wuxiamate.focus.dto.response.AutoEndedFocusSessionResponse;
import com.wuxiamate.focus.dto.response.StartFocusSessionResponse;
import com.wuxiamate.focus.service.FocusSessionService;
import com.wuxiamate.focus.service.FocusSessionService.StartResult;
import com.wuxiamate.focus.service.SessionEventService;
import com.wuxiamate.focus.service.SessionEventService.Result;
import com.wuxiamate.global.annotation.LoginUser;
import com.wuxiamate.global.response.ApiResponse;

// ... 기존 구현 생략

@RestController
@RequestMapping("/api/sessions")
@RequiredArgsConstructor
public class FocusSessionController {
	private final FocusSessionService focusSessionService;
	private final SessionEventService sessionEventService;

	@PostMapping(value = "/{sessionId}/events", consumes = MediaType.APPLICATION_JSON_VALUE)
	public ApiResponse<Result> events(@LoginUser UUID userId, @PathVariable("sessionId") UUID sessionId,
			@Valid @RequestBody SessionEventsRequest request) {
		return ApiResponse.ok(sessionEventService.record(userId, sessionId, request));
	}
```
