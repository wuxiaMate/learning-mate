package com.wuxiamate.room.dto.request;

import java.util.UUID;

import com.wuxiamate.room.dto.RoomSeatChoice;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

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
		return new RoomSeatChoice(displayMode, petLook, Boolean.TRUE.equals(videoAgreed));
	}
}
