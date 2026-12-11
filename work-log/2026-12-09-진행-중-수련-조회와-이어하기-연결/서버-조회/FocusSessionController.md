# FocusSessionController.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/focus/controller/FocusSessionController.java)

## 역할과 변경 내용

로그인 사용자와 기기 UUID를 읽어 활성 세션과 자동 종료 결과를 조회한다.

## 핵심 코드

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

import com.wuxiamate.focus.dto.request.StartFocusSessionRequest;
import com.wuxiamate.focus.dto.response.AutoEndedFocusSessionResponse;
import com.wuxiamate.focus.dto.response.StartFocusSessionResponse;
import com.wuxiamate.focus.service.FocusSessionService;
import com.wuxiamate.focus.service.FocusSessionService.StartResult;
import com.wuxiamate.global.annotation.LoginUser;
import com.wuxiamate.global.response.ApiResponse;

// ... 기존 구현 생략

@RestController
@RequestMapping("/api/sessions")
@RequiredArgsConstructor
public class FocusSessionController {
	private final FocusSessionService focusSessionService;

	@GetMapping("/active")
	public ApiResponse<StartFocusSessionResponse> active(
			@LoginUser UUID userId, @RequestParam("clientDeviceId") UUID clientDeviceId) {
		return ApiResponse.ok(focusSessionService.active(userId, clientDeviceId)
				.map(StartFocusSessionResponse::from).orElse(null));
	}

	@GetMapping("/{sessionId}/recovery-result")
	public ApiResponse<AutoEndedFocusSessionResponse> recoveryResult(
			@LoginUser UUID userId, @PathVariable("sessionId") UUID sessionId) {
		return ApiResponse.ok(AutoEndedFocusSessionResponse.from(focusSessionService.autoEnded(userId, sessionId)));
	}
```
