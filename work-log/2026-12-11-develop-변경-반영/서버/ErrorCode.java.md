# ErrorCode.java

수련 종료·시각 오류와 보상 오류를 함께 유지한다. [원본 파일](../../../backend/src/main/java/com/wuxiamate/global/exception/ErrorCode.java)

```java
// 수정
package com.wuxiamate.global.exception;
// … 기존 구현 생략

// 수정
import org.springframework.http.HttpStatus;
// … 기존 구현 생략

// 수정
public enum ErrorCode {
// … 기존 구현 생략

// 수정
    SESSION_NOT_FOUND(HttpStatus.NOT_FOUND, "수련을 찾을 수 없어요."),
    SESSION_ON_OTHER_DEVICE(HttpStatus.CONFLICT, "다른 기기에서 수련 중이에요."),
    SESSION_ALREADY_ACTIVE(HttpStatus.CONFLICT, "이미 진행 중인 수련이 있어요."),
    SESSION_REWARD_NOT_FOUND(HttpStatus.NOT_FOUND, "저장된 수련 보상을 찾을 수 없어요."),
    SESSION_REWARD_NOT_READY(HttpStatus.CONFLICT, "수련 결과가 아직 확정되지 않았어요."),
    SESSION_ALREADY_ENDED(HttpStatus.CONFLICT, "이미 끝난 수련이에요."),
    INVALID_EVENT_TIME(HttpStatus.BAD_REQUEST, "수련 이벤트 시각을 확인해 주세요."),
    CONCURRENT_MODIFICATION(HttpStatus.CONFLICT, "다른 곳에서 바뀌었어요. 새로 불러온 뒤 다시 시도해 주세요."),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "잠시 후 다시 시도해 주세요.");
// … 기존 구현 생략
```
