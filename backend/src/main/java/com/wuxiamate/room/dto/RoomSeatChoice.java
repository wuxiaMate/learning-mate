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
