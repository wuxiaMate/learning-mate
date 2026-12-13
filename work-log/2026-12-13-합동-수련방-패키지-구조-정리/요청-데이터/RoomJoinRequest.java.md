# RoomJoinRequest.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/dto/request/RoomJoinRequest.java) · [전체 변경 기록](../README.md)

입장에 필요한 비밀번호, 닉네임과 자리 설정을 받는다. 입장 서비스가 다른 패키지에서 선택값을 읽을 수 있도록 두 변환 메서드를 공개했다.

이전 위치는 `backend/src/main/java/com/wuxiamate/room/RoomJoinRequest.java`이다.

```java
// 수정 — 패키지와 참조 경로 반영
package com.wuxiamate.room.dto.request;

import com.wuxiamate.room.dto.RoomSeatChoice;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RoomJoinRequest(
		@Pattern(regexp = "[0-9]{4,8}") String password,
		@Size(max = 12) String nickname,
		@Size(max = 30) String statusMessage,
		RoomSeatChoice.Mode displayMode,
		RoomSeatChoice.PetLook petLook,
		Boolean videoAgreed) {
	public RoomSeatChoice seatChoice() {
		return new RoomSeatChoice(displayMode, petLook, Boolean.TRUE.equals(videoAgreed));
	}

	public boolean specifiesSeat() {
		return nickname != null || statusMessage != null || displayMode != null || petLook != null;
	}
}
```

## 선언부 주석 보완

선언 앞에서 역할과 처리 순서를 확인할 수 있도록 정리했다. 실행 로직은 유지했다.

```java
// 추가 · 선언부에서 처리 순서와 적용 조건 안내
/** 방 입장 암호와 별명·좌석 설정 */
public record RoomJoinRequest(
		@Pattern(regexp = "[0-9]{4,8}") String password,
		@Size(max = 12) String nickname,
		@Size(max = 30) String statusMessage,
		RoomSeatChoice.Mode displayMode,
		RoomSeatChoice.PetLook petLook,
		Boolean videoAgreed) {
	/** 1. 좌석 표시·영물 선택과 영상 동의 여부를 입장 설정으로 변환 */
	public RoomSeatChoice seatChoice() {
// … 기존 구현 생략
```
