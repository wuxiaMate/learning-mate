# RoomActivityPage.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/dto/response/RoomActivityPage.java) · [전체 변경 기록](../README.md)

방 활동과 다음 페이지 조회 기준을 반환한다. 응답에 종속된 Item도 함께 옮겼다.

이전 위치는 `backend/src/main/java/com/wuxiamate/room/RoomActivityService.java 내부 Page`이다.

```java
// 추가 — 중첩 타입을 분리
package com.wuxiamate.room.dto.response;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record RoomActivityPage(List<Item> items, UUID nextBeforeId) {
	public record Item(UUID id, String type, String nickname, Instant occurredAt) {
	}
}
```

## 선언부 주석 보완

선언 앞에서 역할과 처리 순서를 확인할 수 있도록 정리했다. 실행 로직은 유지했다.

```java
// 추가 · 선언부에서 처리 순서와 적용 조건 안내
/** 활동 내역과 다음 조회 기준점 */
public record RoomActivityPage(List<Item> items, UUID nextBeforeId) {
	/** 활동 사건 한 건 */
	public record Item(UUID id, String type, String nickname, Instant occurredAt) {
// … 기존 구현 생략
```
