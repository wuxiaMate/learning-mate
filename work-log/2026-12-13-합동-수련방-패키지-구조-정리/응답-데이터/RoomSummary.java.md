# RoomSummary.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/dto/response/RoomSummary.java) · [전체 변경 기록](../README.md)

입장 전에 공개하는 방 요약 정보를 모은다. 방 목록과 초대 링크 조회가 같은 응답을 쓴다.

이전 위치는 `backend/src/main/java/com/wuxiamate/room/RoomSummary.java`이다.

```java
// 수정 — 패키지와 참조 경로 반영
package com.wuxiamate.room.dto.response;

import java.util.UUID;

import com.wuxiamate.room.enums.RoomCategory;

/** Public directory card, limited to information visible before joining. */
public record RoomSummary(UUID id, String name, RoomCategory category, int goalMinutes, int capacity,
		String description, boolean passwordProtected, int memberCount, int studyingCount, boolean member) {
}
```

## 선언부 주석 보완

선언 앞에서 역할과 처리 순서를 확인할 수 있도록 정리했다. 실행 로직은 유지했다.

```java
// 추가 · 선언부에서 처리 순서와 적용 조건 안내
/** 입장 전에 공개 가능한 수련방 요약 */
public record RoomSummary(UUID id, String name, RoomCategory category, int goalMinutes, int capacity,
		String description, boolean passwordProtected, int memberCount, int studyingCount, boolean member) {
// … 기존 구현 생략
```
