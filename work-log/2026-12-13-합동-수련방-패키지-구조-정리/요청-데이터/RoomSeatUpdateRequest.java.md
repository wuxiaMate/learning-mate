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
