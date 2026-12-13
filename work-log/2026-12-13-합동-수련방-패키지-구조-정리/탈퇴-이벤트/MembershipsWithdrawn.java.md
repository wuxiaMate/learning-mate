# MembershipsWithdrawn.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/event/MembershipsWithdrawn.java) · [전체 변경 기록](../README.md)

탈퇴 트랜잭션에서 대상 사용자와 방 목록을 전달한다. 웹소켓 리스너에서 관리 서비스의 내부 타입을 참조할 필요가 없어졌다.

이전 위치는 `backend/src/main/java/com/wuxiamate/room/RoomAdministration.java 내부 MembershipsWithdrawn`이다.

```java
// 추가 — 중첩 타입을 분리
package com.wuxiamate.room.event;

import java.util.List;
import java.util.UUID;

public record MembershipsWithdrawn(UUID userId, List<UUID> roomIds) {
}
```
