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

## 선언부 주석 보완

선언 앞에서 역할과 처리 순서를 확인할 수 있도록 정리했다. 실행 로직은 유지했다.

```java
// 추가 · 선언부에서 처리 순서와 적용 조건 안내
/** 초대 코드와 만료 시각 */
public record RoomInvite(String code, Instant expiresAt) {
// … 기존 구현 생략
```
