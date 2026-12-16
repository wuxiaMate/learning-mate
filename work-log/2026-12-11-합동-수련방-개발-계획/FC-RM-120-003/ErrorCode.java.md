# ErrorCode.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/global/exception/ErrorCode.java)

카메라를 선택했을 때 현재 입장의 동의가 없는 경우 안내할 오류다.

```java
import org.springframework.http.HttpStatus;

public enum ErrorCode {
    // ... 기존 오류 생략
    ROOM_VIDEO_CONSENT_REQUIRED(HttpStatus.BAD_REQUEST, "이 방에서 카메라 영상 공유에 동의해 주세요."),
    // ... 기존 오류 생략
}
```
