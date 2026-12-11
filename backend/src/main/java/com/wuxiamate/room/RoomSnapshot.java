package com.wuxiamate.room;

import java.util.List;
import java.util.UUID;

public record RoomSnapshot(RoomSummary room, int roomVersion, String hostNickname, String pinnedNotice,
		int studyingCount, int achievedCount, List<Seat> seats) {
	public record Seat(UUID id, String nickname, String statusMessage, boolean host, boolean me,
			RoomSeatChoice.Mode displayMode, RoomSeatChoice.PetLook petLook, long todaySeconds, State state, int version) {
	}

	public enum State {
		STUDYING, AWAY, IDLE, OFFLINE
	}
}
