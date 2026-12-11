# ErrorCode.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/global/exception/ErrorCode.java)

이벤트 시각 오류는 400, 끝난 세션의 새 요청은 409로 전달한다.

```java
// 수정
import org.springframework.http.HttpStatus;

public enum ErrorCode {

// ... 기존 구현 생략

    SESSION_NOT_FOUND(HttpStatus.NOT_FOUND, "수련을 찾을 수 없어요."),
    SESSION_ON_OTHER_DEVICE(HttpStatus.CONFLICT, "다른 기기에서 수련 중이에요."),
    SESSION_ALREADY_ACTIVE(HttpStatus.CONFLICT, "이미 진행 중인 수련이 있어요."),
    SESSION_ALREADY_ENDED(HttpStatus.CONFLICT, "이미 끝난 수련이에요."),
    INVALID_EVENT_TIME(HttpStatus.BAD_REQUEST, "수련 이벤트 시각을 확인해 주세요."),
```
