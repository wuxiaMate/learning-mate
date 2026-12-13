package com.wuxiamate.room.dto.request;

import com.wuxiamate.room.dto.RoomSeatChoice;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** 방 입장 암호와 별명·좌석 설정 */
public record RoomJoinRequest(
		@Pattern(regexp = "[0-9]{4,8}") String password,
		@Size(max = 12) String nickname,
		@Size(max = 30) String statusMessage,
		RoomSeatChoice.Mode displayMode,
		RoomSeatChoice.PetLook petLook,
		Boolean videoAgreed) {
	/** 1. 좌석 표시·영물 선택과 영상 동의 여부를 입장 설정으로 변환 */
	public RoomSeatChoice seatChoice() {
		return new RoomSeatChoice(displayMode, petLook, Boolean.TRUE.equals(videoAgreed));
	}

	/** 1. 별명·상태·표시 방식·영물 중 명시된 값이 있는지 확인 */
	public boolean specifiesSeat() {
		return nickname != null || statusMessage != null || displayMode != null || petLook != null;
	}
}
