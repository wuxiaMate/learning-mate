package com.wuxiamate.room.dto.response;

import java.util.List;
import java.util.UUID;

import com.wuxiamate.room.dto.RoomSeatChoice;

public record RoomSnapshot(RoomSummary room, int roomVersion, String hostNickname, String nicknameRule, String pinnedNotice,
		String latestNotice, int studyingCount, int achievedCount, List<Seat> seats) {
	public record Seat(UUID id, String nickname, String statusMessage, boolean host, boolean me,
			RoomSeatChoice.Mode displayMode, RoomSeatChoice.PetLook petLook, long todaySeconds, State state, int version) {
		public Seat disconnecting() {
			return new Seat(id, nickname, statusMessage, host, me, displayMode, petLook, todaySeconds, State.DISCONNECTING, version);
		}
	}

	public enum State {
		STUDYING, AWAY, IDLE, DISCONNECTING, OFFLINE
	}
}
