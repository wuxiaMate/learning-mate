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

## 선언부 주석 보완

선언 앞에서 역할과 처리 순서를 확인할 수 있도록 정리했다. 실행 로직은 유지했다.

```java
// 추가 · 선언부에서 처리 순서와 적용 조건 안내
/** 회원 탈퇴 처리 후 연결을 종료할 대상 */
public record MembershipsWithdrawn(UUID userId, List<UUID> roomIds) {
// … 기존 구현 생략
```
