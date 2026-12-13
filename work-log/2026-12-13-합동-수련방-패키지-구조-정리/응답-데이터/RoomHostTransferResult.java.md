# RoomHostTransferResult.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/dto/response/RoomHostTransferResult.java) · [전체 변경 기록](../README.md)

방장 이양이 끝난 후 멤버 ID와 갱신 버전을 반환한다.

이전 위치는 `backend/src/main/java/com/wuxiamate/room/RoomAdministration.java 내부 HostTransferResult`이다.

```java
// 추가 — 중첩 타입을 분리
package com.wuxiamate.room.dto.response;

import java.util.UUID;

public record RoomHostTransferResult(UUID memberId, int version) {
}
```
