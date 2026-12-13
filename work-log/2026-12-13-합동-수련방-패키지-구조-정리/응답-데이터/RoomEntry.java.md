# RoomEntry.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/dto/response/RoomEntry.java) · [전체 변경 기록](../README.md)

입장 준비 정보와 멤버, 참여 결과를 묶는다. DAO와 입장 서비스가 같은 멤버 타입을 사용한다.

이전 위치는 `backend/src/main/java/com/wuxiamate/room/RoomEntry.java`이다.

```java
// 수정 — 패키지와 참조 경로 반영
package com.wuxiamate.room.dto.response;

import java.util.UUID;

import com.wuxiamate.room.dto.RoomSeatChoice;

public record RoomEntry(RoomSummary room, String nicknameRule, boolean owned, boolean passwordRequired,
		Member member) {
	public record Member(UUID id, String nickname, String statusMessage,
			RoomSeatChoice.Mode displayMode, RoomSeatChoice.PetLook petLook, int version) {
	}

	public record Participation(UUID participationId, RoomEntry entry, RoomSeatChoice.Mode displayMode) {
	}
}
```

## 선언부 주석 보완

선언 앞에서 역할과 처리 순서를 확인할 수 있도록 정리했다. 실행 로직은 유지했다.

```java
// 추가 · 선언부에서 처리 순서와 적용 조건 안내
/** 입장 전 방 정보와 본인 멤버십 */
public record RoomEntry(RoomSummary room, String nicknameRule, boolean owned, boolean passwordRequired,
		Member member) {
	/** 방별 별명과 좌석 설정을 가진 멤버십 */
	public record Member(UUID id, String nickname, String statusMessage,
			RoomSeatChoice.Mode displayMode, RoomSeatChoice.PetLook petLook, int version) {
// … 기존 구현 생략
```
