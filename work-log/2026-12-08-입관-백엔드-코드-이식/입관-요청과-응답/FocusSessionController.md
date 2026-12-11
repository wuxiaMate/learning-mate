# FocusSessionController.java · 입관 요청과 상태 코드

원본 파일은 [backend/src/main/java/com/wuxiamate/focus/controller/FocusSessionController.java](../../../backend/src/main/java/com/wuxiamate/focus/controller/FocusSessionController.java)에서 확인할 수 있다.

## 역할과 변경 내용

`@LoginUser`로 UUID를 받고 `@Valid`로 JSON을 검증한다. `start()`는 새 세션 `201`, 같은 입관의 재시도 `200`과 공통 응답 본문을 반환한다.

## 핵심 코드

```java
import java.util.UUID;
import com.wuxiamate.global.annotation.LoginUser;

@RestController
@RequestMapping("/api/sessions")
public class FocusSessionController {
    // ... 서비스 필드와 관련 import 생략

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<StartFocusSessionResponse>> start(
            @LoginUser UUID userId, @Valid @RequestBody StartFocusSessionRequest request) {
        StartResult result = focusSessionService.start(userId, request);
        // 수정: 새 입관과 재시도의 응답 상태를 구분한다.
        HttpStatus status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(ApiResponse.ok(StartFocusSessionResponse.from(result.session())));
    }
}
```
