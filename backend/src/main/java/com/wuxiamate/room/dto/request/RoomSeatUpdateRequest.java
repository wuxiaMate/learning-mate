package com.wuxiamate.room.dto.request;

import java.util.UUID;

import com.wuxiamate.room.dto.RoomSeatChoice;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 별명과 좌석 표시 변경 요청 (수련방 영상 공유는 종료, 좌석은 영물로만 표시) */
public record RoomSeatUpdateRequest(
		@NotNull UUID participationId,
		@NotNull @Min(0) Integer version,
		@NotBlank @Size(max = 12) String nickname,
		@Size(max = 30) String statusMessage,
		RoomSeatChoice.PetLook petLook) {
	/** 1. 영물 선택을 입장 설정으로 변환 */
	public RoomSeatChoice seatChoice() {
		return new RoomSeatChoice(RoomSeatChoice.Mode.PET, petLook, false);
	}
}
