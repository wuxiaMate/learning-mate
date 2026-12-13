package com.wuxiamate.room.dto.response;

import java.util.UUID;

import com.wuxiamate.room.dto.RoomSeatChoice;

public record RoomEntry(RoomSummary room, String nicknameRule, boolean owned, boolean passwordRequired,
		Member member) {
	public record Member(UUID id, String nickname, String statusMessage,
			RoomSeatChoice.Mode displayMode, RoomSeatChoice.PetLook petLook, int version) {
	}

	public record Participation(UUID participationId, RoomEntry entry, RoomSeatChoice.Mode displayMode) {
	}
}
