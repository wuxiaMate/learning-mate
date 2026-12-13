package com.wuxiamate.room.dto;

import java.time.Instant;

import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;

/** 이번 입장의 좌석 표시 방식과 명시적 영상 동의 */
public record RoomSeatChoice(Mode displayMode, PetLook petLook, boolean videoAgreed) {
	/** 1. 기본 표시 방식은 영물, 기본 외형은 흰색으로 보완 */
	public RoomSeatChoice {
		displayMode = displayMode == null ? Mode.PET : displayMode;
		petLook = petLook == null ? PetLook.WHITE : petLook;
	}

	/**
	 * 1. 영물 모드면 동의 시각 없이 반환
	 * 2. 카메라 동의 누락 시 ROOM_VIDEO_CONSENT_REQUIRED, 동의 시 입장 시각 반환
	 */
	public Instant consentedAt(Instant enteredAt) {
		if (displayMode == Mode.PET) {
			return null;
		}
		if (!videoAgreed) {
			throw new BusinessException(ErrorCode.ROOM_VIDEO_CONSENT_REQUIRED);
		}
		return enteredAt;
	}

	/** 좌석에 표시할 영상 또는 영물 */
	public enum Mode {
		CAMERA, PET
	}

	/** 영물의 외형 선택값 */
	public enum PetLook {
		WHITE, GOLD, INK
	}
}
