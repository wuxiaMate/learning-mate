package com.wuxiamate.room.dto.request;

import com.wuxiamate.room.dto.RoomSeatChoice;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** 방 입장 암호와 별명·좌석 설정 (수련방 영상 공유는 종료, 좌석은 영물로만 표시) */
public record RoomJoinRequest(
		@Pattern(regexp = "[0-9]{4,8}") String password,
		@Size(max = 12) String nickname,
		@Size(max = 30) String statusMessage,
		RoomSeatChoice.PetLook petLook) {
	/** 1. 영물 선택을 입장 설정으로 변환 */
	public RoomSeatChoice seatChoice() {
		return new RoomSeatChoice(RoomSeatChoice.Mode.PET, petLook, false);
	}

	/** 1. 별명·상태·영물 중 명시된 값이 있는지 확인 */
	public boolean specifiesSeat() {
		return nickname != null || statusMessage != null || petLook != null;
	}
}
