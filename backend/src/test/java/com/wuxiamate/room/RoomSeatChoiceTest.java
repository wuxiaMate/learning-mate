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
