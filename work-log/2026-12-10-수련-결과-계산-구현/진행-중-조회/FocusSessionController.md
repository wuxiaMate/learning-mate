# FocusSessionController.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/controller/FocusSessionController.java)

활성 조회 결과에서 세션 정보와 계산된 순공을 응답에 넣는다.

```java
// 수정 또는 추가
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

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

// ... 기존 구현 생략

	@GetMapping("/active")
	public ApiResponse<StartFocusSessionResponse> active(
			@LoginUser UUID userId, @RequestParam("clientDeviceId") UUID clientDeviceId) {
		return ApiResponse.ok(focusSessionService.active(userId, clientDeviceId)
				.map(StartFocusSessionResponse::fromActive).orElse(null));
	}
```
