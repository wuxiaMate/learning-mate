# RoomSeatUpdateRequest.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/dto/request/RoomSeatUpdateRequest.java) · [전체 변경 기록](../README.md)

입장 이후 자리 표시 방식과 동의를 변경한다. 서비스에서 호출하는 seatChoice를 공개했다.

이전 위치는 `backend/src/main/java/com/wuxiamate/room/RoomSeatUpdateRequest.java`이다.

```java
// 수정 — 패키지와 참조 경로 반영
package com.wuxiamate.room.dto.request;

import java.util.UUID;

import com.wuxiamate.room.dto.RoomSeatChoice;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RoomSeatUpdateRequest(
		@NotNull UUID participationId,
		@NotNull @Min(0) Integer version,
		@NotBlank @Size(max = 12) String nickname,
		@Size(max = 30) String statusMessage,
		@NotNull RoomSeatChoice.Mode displayMode,
		RoomSeatChoice.PetLook petLook,
		Boolean videoAgreed) {
	public RoomSeatChoice seatChoice() {
		return new RoomSeatChoice(displayMode, petLook, Boolean.TRUE.equals(videoAgreed));
	}
}
```

## 선언부 주석 보완

선언 앞에서 역할과 처리 순서를 확인할 수 있도록 정리했다. 실행 로직은 유지했다.

```java
// 추가 · 선언부에서 처리 순서와 적용 조건 안내
/** 좌석의 표시 방식과 영상 공유 동의 변경 요청 */
public record RoomSeatUpdateRequest(
		@NotNull UUID participationId,
		@NotNull @Min(0) Integer version,
		@NotBlank @Size(max = 12) String nickname,
		@Size(max = 30) String statusMessage,
		@NotNull RoomSeatChoice.Mode displayMode,
		RoomSeatChoice.PetLook petLook,
		Boolean videoAgreed) {
	/** 1. 좌석 표시·영물 선택과 영상 동의 여부를 입장 설정으로 변환 */
	public RoomSeatChoice seatChoice() {
// … 기존 구현 생략
```
