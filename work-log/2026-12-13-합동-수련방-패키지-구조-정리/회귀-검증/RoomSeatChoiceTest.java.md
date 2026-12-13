# RoomSeatChoiceTest.java

[원본 파일](../../../backend/src/test/java/com/wuxiamate/room/RoomSeatChoiceTest.java) · [전체 변경 기록](../README.md)

영물 기본값과 카메라 동의 검증을 담당한다. 변경된 공용 DTO와 내부 열거형을 가져온다.

파일 위치는 그대로 유지했다.

```java
// 수정 — 패키지와 참조 경로 반영
package com.wuxiamate.room;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;

import org.junit.jupiter.api.Test;

import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.room.dto.RoomSeatChoice;
import com.wuxiamate.room.dto.RoomSeatChoice.Mode;
import com.wuxiamate.room.dto.RoomSeatChoice.PetLook;

class RoomSeatChoiceTest {
	@Test
	void petIsDefaultAndNeverRecordsCameraConsent() {
		var choice = new RoomSeatChoice(null, null, true);
		assertThat(choice.displayMode()).isEqualTo(Mode.PET);
		assertThat(choice.petLook()).isEqualTo(PetLook.WHITE);
		assertThat(choice.consentedAt(Instant.EPOCH)).isNull();
	}

	@Test
	void cameraRequiresConsentForTheCurrentEntry() {
		var earlier = Instant.parse("2026-12-10T03:00:00Z");
		var later = earlier.plusSeconds(60);
		var camera = new RoomSeatChoice(Mode.CAMERA, PetLook.GOLD, true);
		assertThat(camera.consentedAt(earlier)).isEqualTo(earlier);
		assertThatThrownBy(() -> new RoomSeatChoice(Mode.CAMERA, PetLook.GOLD, false).consentedAt(later))
				.isInstanceOf(BusinessException.class)
				.hasMessage("이 방에서 카메라 영상 공유에 동의해 주세요.");
		assertThat(camera.consentedAt(later)).isEqualTo(later);
	}
}
```

## 선언부 주석 보완

선언 앞에서 역할과 처리 순서를 확인할 수 있도록 정리했다. 실행 로직은 유지했다.

```java
// 추가 · 선언부에서 처리 순서와 적용 조건 안내
/** 입장별 영상 동의와 기본 표시 검증 */
class RoomSeatChoiceTest {
	/** 1. 영물 기본값과 카메라 동의 시각 미저장 검증 */
	@Test
// … 기존 구현 생략
```
