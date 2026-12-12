# ErrorCode.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/global/exception/ErrorCode.java)

다른 멤버의 방장 권한 또는 위임 가능한 멤버가 없을 때 사용하는 오류를 정의한다.

```java
public enum ErrorCode {
    // ... 기존 오류 생략
    ROOM_HOST_REQUIRED(HttpStatus.FORBIDDEN, "방장만 할 수 있어요."), // 추가
    ROOM_MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "방 멤버를 찾을 수 없어요."),
    // ... 기존 오류 생략
}
```
