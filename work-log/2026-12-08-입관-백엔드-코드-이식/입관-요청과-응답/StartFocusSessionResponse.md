# StartFocusSessionResponse.java · 입관 응답과 세션 정보

원본 파일은 [backend/src/main/java/com/wuxiamate/focus/dto/response/StartFocusSessionResponse.java](../../../backend/src/main/java/com/wuxiamate/focus/dto/response/StartFocusSessionResponse.java)에서 확인할 수 있다.

## 역할과 변경 내용

`from()`은 세션에서 UUID, 회차와 수련 설정, 현재 상태를 읽어 응답으로 만든다.

## 핵심 코드

```java
import java.time.Instant;
import java.util.UUID;
// ... 도메인 import 생략

public record StartFocusSessionResponse(
        // 수정: UUID와 사용자별 회차를 반환한다.
        UUID id,
        int roundNo,
        SessionKind kind,
        SessionStatus status,
        SessionState currentState,
        String title,
        Integer targetSeconds,
        SessionPlace placeCode,
        Instant startedAt) {

    public static StartFocusSessionResponse from(FocusSession session) {
        return new StartFocusSessionResponse(
                session.getId(), session.getRoundNo(), session.getKind(), session.getStatus(),
                session.getCurrentState(), session.getTitle(), session.getTargetSeconds(),
                session.getPlaceCode(), session.getStartedAt());
    }
}
```
