# RoomDirectory.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/dto/response/RoomDirectory.java) · [전체 변경 기록](../README.md)

공개 방 목록, 개수, 현재 참여 중인 방 ID를 반환한다.

이전 위치는 `backend/src/main/java/com/wuxiamate/room/RoomController.java 내부 Directory`이다.

```java
// 추가 — 중첩 타입을 분리
package com.wuxiamate.room.dto.response;

import java.util.List;
import java.util.UUID;

public record RoomDirectory(List<RoomSummary> rooms, int totalCount, UUID activeRoomId) {
}
```

## 선언부 주석 보완

선언 앞에서 역할과 처리 순서를 확인할 수 있도록 정리했다. 실행 로직은 유지했다.

```java
// 추가 · 선언부에서 처리 순서와 적용 조건 안내
/** 공개 수련방 목록 */
public record RoomDirectory(List<RoomSummary> rooms, int totalCount, UUID activeRoomId) {
// … 기존 구현 생략
```
