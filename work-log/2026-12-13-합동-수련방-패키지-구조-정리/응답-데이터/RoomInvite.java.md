# RoomInvite.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/dto/response/RoomInvite.java) · [전체 변경 기록](../README.md)

초대 코드와 만료 시각을 담는다. 서비스와 매퍼가 같은 응답 타입을 참조한다.

이전 위치는 `backend/src/main/java/com/wuxiamate/room/RoomInviteService.java 내부 Invite`이다.

```java
// 추가 — 중첩 타입을 분리
package com.wuxiamate.room.dto.response;

import java.time.Instant;

public record RoomInvite(String code, Instant expiresAt) {
}
```
