# ErrorCode.java · 진행 중 수련 충돌

원본 파일은 [backend/src/main/java/com/wuxiamate/global/exception/ErrorCode.java](../../../backend/src/main/java/com/wuxiamate/global/exception/ErrorCode.java)에서 확인할 수 있다.

## 역할과 변경 내용

기존 공통 오류 응답에 `SESSION_ALREADY_ACTIVE`와 `409`를 연결했다.

## 핵심 코드

```java
import org.springframework.http.HttpStatus;

public enum ErrorCode {
    // ... 앞의 공통 오류 코드 생략
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "지원하지 않는 요청이에요."),
    // 추가: 진행 중인 수련과 새로운 입관 요청이 충돌한 경우
    SESSION_ALREADY_ACTIVE(HttpStatus.CONFLICT, "이미 진행 중인 수련이 있어요."),
    CONCURRENT_MODIFICATION(HttpStatus.CONFLICT, "다른 곳에서 바뀌었어요. 새로 불러온 뒤 다시 시도해 주세요."),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "잠시 후 다시 시도해 주세요.");

    // ... 공통 상태·안내 문구 처리 생략
}
```
