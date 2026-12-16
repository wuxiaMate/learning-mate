# ErrorCode.java · FC-QT-100-005

[원본](../../../backend/src/main/java/com/wuxiamate/global/exception/ErrorCode.java) · [작업 기록](../README.md)

미달·기간 변경·미선정을 구분한다. 수령 재검증과 원장·내공 단일 지급 구현에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```java
package com.wuxiamate.global.exception;
// … 기존 구현 생략
import org.springframework.http.HttpStatus;
// … 기존 구현 생략
    ROOM_NICKNAME_TAKEN(HttpStatus.CONFLICT, "이 방에 같은 닉네임이 있어요."),
    ROOM_PASSWORD_MISMATCH(HttpStatus.FORBIDDEN, "비밀번호가 맞지 않아요."),
    ROOM_PASSWORD_LIMIT(HttpStatus.TOO_MANY_REQUESTS, "1분 뒤에 비밀번호를 다시 입력해 주세요."),
    ROOM_VIDEO_CONSENT_REQUIRED(HttpStatus.BAD_REQUEST, "이 방에서 카메라 영상 공유에 동의해 주세요."),
// 수정 · 미달·기간 변경·미선정을 구분한다
    QUEST_NOT_COMPLETED(HttpStatus.CONFLICT, "아직 퀘스트를 다 채우지 못했어요"),
    QUEST_EXPIRED(HttpStatus.CONFLICT, "퀘스트 기간이나 목록이 바뀌었어요. 다시 확인해 주세요."),
    QUEST_NOT_SELECTED(HttpStatus.NOT_FOUND, "선정된 퀘스트가 아니에요."),
    SESSION_NOT_FOUND(HttpStatus.NOT_FOUND, "수련을 찾을 수 없어요."),
    SESSION_ON_OTHER_DEVICE(HttpStatus.CONFLICT, "다른 기기에서 수련 중이에요."),
    SESSION_ALREADY_ACTIVE(HttpStatus.CONFLICT, "이미 진행 중인 수련이 있어요."),
    SESSION_REWARD_NOT_FOUND(HttpStatus.NOT_FOUND, "저장된 수련 보상을 찾을 수 없어요."),
    SESSION_REWARD_NOT_READY(HttpStatus.CONFLICT, "수련 결과가 아직 확정되지 않았어요."),
```
