# StartFocusSessionRequest.java · 입관 요청 필드와 검증

원본 파일은 [backend/src/main/java/com/wuxiamate/focus/dto/request/StartFocusSessionRequest.java](../../../backend/src/main/java/com/wuxiamate/focus/dto/request/StartFocusSessionRequest.java)에서 확인할 수 있다.

## 역할과 변경 내용

`clientKey`는 재시도 키이고 `clientDeviceId`는 브라우저 기기 표시다. 수련 종류, 이름, 목표 초, 장소, 시작 시각을 받고, 타입·필수 값·길이·범위를 검증한다.

## 핵심 코드

```java
import java.time.OffsetDateTime;
import java.util.UUID;
// ... 검증·도메인 import 생략

public record StartFocusSessionRequest(
        // 추가: 입관 요청을 구별하고 요청을 보낸 기기를 확인한다.
        @NotNull UUID clientKey,
        @NotNull UUID clientDeviceId,
        @NotNull SessionKind kind,
        @NotBlank @TextLength(max = 100) String title,
        @Min(60) @Max(10800) Integer targetSeconds,
        @NotNull SessionPlace placeCode,
        @NotNull OffsetDateTime startedAt) {
}
```
