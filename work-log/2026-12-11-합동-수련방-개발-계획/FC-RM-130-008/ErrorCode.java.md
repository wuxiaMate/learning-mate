# ErrorCode.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/global/exception/ErrorCode.java)

다른 멤버가 남아 있는데 방장이 위임 없이 방을 그만두려는 경우를 안내한다.

```java
public enum ErrorCode {
    // ... 기존 오류 생략
    ROOM_HOST_TRANSFER_REQUIRED(HttpStatus.CONFLICT, "방을 그만두려면 먼저 다른 멤버에게 방장을 넘겨 주세요."),
    // ... 기존 오류 생략
}
```
