# ErrorCode.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/global/exception/ErrorCode.java)

비밀번호 불일치·재시도 제한, 닉네임 규칙과 중복, 정원, 닫힘, 다른 방 동시 접속 오류를 정의한다.

```java
import org.springframework.http.HttpStatus;

public enum ErrorCode {
    // ... 기존 오류 생략
    ROOM_FULL(HttpStatus.CONFLICT, "방 정원이 모두 찼어요."),
    ROOM_ALREADY_PRESENT(HttpStatus.CONFLICT, "다른 방에서 먼저 나가 주세요."),
    ROOM_NICKNAME_INVALID(HttpStatus.BAD_REQUEST, "닉네임은 2~12자로 방 규칙에 맞게 적어 주세요."),
    ROOM_NICKNAME_TAKEN(HttpStatus.CONFLICT, "이 방에 같은 닉네임이 있어요."),
    ROOM_PASSWORD_MISMATCH(HttpStatus.FORBIDDEN, "비밀번호가 맞지 않아요."),
    ROOM_PASSWORD_LIMIT(HttpStatus.TOO_MANY_REQUESTS, "1분 뒤에 비밀번호를 다시 입력해 주세요."),
    // ... 기존 오류 생략
}
```
