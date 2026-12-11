# ErrorCode.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/global/exception/ErrorCode.java)

현재 멤버 수보다 작은 정원을 요청했을 때 충돌을 반환한다.

```java
public enum ErrorCode {
    // ... 기존 오류 생략
    ROOM_CAPACITY_BELOW_MEMBERS(HttpStatus.CONFLICT, "현재 멤버 수보다 정원을 줄일 수 없어요."),
    // ... 기존 오류 생략
}
```
