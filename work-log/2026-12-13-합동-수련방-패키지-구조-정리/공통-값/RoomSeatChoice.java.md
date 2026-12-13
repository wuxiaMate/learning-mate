# RoomSeatChoice.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/dto/RoomSeatChoice.java) · [전체 변경 기록](../README.md)

카메라·영물 선택과 영상 공유 동의를 검증한다. 입장과 자리 수정에서 함께 사용하는 값이다.

이전 위치는 `backend/src/main/java/com/wuxiamate/room/RoomSeatChoice.java`이다.

```java
// 수정 — 패키지와 참조 경로 반영
package com.wuxiamate.room.dto;

import java.time.Instant;

import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;

/** Seat preference and explicit video agreement for the current entry. */
public record RoomSeatChoice(Mode displayMode, PetLook petLook, boolean videoAgreed) {
	public RoomSeatChoice {
		displayMode = displayMode == null ? Mode.PET : displayMode;
		petLook = petLook == null ? PetLook.WHITE : petLook;
	}

	public Instant consentedAt(Instant enteredAt) {
		if (displayMode == Mode.PET) {
			return null;
		}
		if (!videoAgreed) {
			throw new BusinessException(ErrorCode.ROOM_VIDEO_CONSENT_REQUIRED);
		}
		return enteredAt;
	}

	public enum Mode {
		CAMERA, PET
	}

	public enum PetLook {
		WHITE, GOLD, INK
	}
}
```

## 선언부 주석 보완

선언 앞에서 역할과 처리 순서를 확인할 수 있도록 정리했다. 실행 로직은 유지했다.

```java
// 추가 · 선언부에서 처리 순서와 적용 조건 안내
/** 이번 입장의 좌석 표시 방식과 명시적 영상 동의 */
public record RoomSeatChoice(Mode displayMode, PetLook petLook, boolean videoAgreed) {
	/** 1. 기본 표시 방식은 영물, 기본 외형은 흰색으로 보완 */
	public RoomSeatChoice {
// … 기존 구현 생략
```
