package com.wuxiamate.room.dto.response;

import java.util.UUID;

import com.wuxiamate.room.dto.RoomSeatChoice;

/** 입장 전 방 정보와 본인 멤버십 */
public record RoomEntry(RoomSummary room, String nicknameRule, boolean owned, boolean passwordRequired,
		Member member) {
	/** 방별 별명과 좌석 설정을 가진 멤버십 */
	public record Member(UUID id, String nickname, String statusMessage,
			RoomSeatChoice.Mode displayMode, RoomSeatChoice.PetLook petLook, int version) {
	}

	/** 현재 입장 식별자와 표시 설정 */
	public record Participation(UUID participationId, RoomEntry entry, RoomSeatChoice.Mode displayMode) {
	}
}
