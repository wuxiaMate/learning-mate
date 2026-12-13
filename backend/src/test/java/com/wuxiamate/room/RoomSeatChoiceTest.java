package com.wuxiamate.room;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;

import org.junit.jupiter.api.Test;

import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.room.dto.RoomSeatChoice;
import com.wuxiamate.room.dto.RoomSeatChoice.Mode;
import com.wuxiamate.room.dto.RoomSeatChoice.PetLook;

/** 입장별 영상 동의와 기본 표시 검증 */
class RoomSeatChoiceTest {
	/** 1. 영물 기본값과 카메라 동의 시각 미저장 검증 */
	@Test
	void petIsDefaultAndNeverRecordsCameraConsent() {
		var choice = new RoomSeatChoice(null, null, true);
		assertThat(choice.displayMode()).isEqualTo(Mode.PET);
		assertThat(choice.petLook()).isEqualTo(PetLook.WHITE);
		assertThat(choice.consentedAt(Instant.EPOCH)).isNull();
	}

	/** 1. 입장마다 동의가 필요하고 없으면 ROOM_VIDEO_CONSENT_REQUIRED 검증 */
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
