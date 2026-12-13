# ErrorCode.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/global/exception/ErrorCode.java)

일반 멤버가 남의 답변 삭제를 요청한 경우 권한 오류를 응답한다.

```java
public enum ErrorCode {
    // ... 기존 항목 생략
    ROOM_REPLY_DELETE_FORBIDDEN(HttpStatus.FORBIDDEN, "답변 작성자와 방장만 삭제할 수 있어요."),
    // ... 이후 항목 생략
}
```
