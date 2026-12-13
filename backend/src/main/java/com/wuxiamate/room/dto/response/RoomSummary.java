package com.wuxiamate.room.dto.response;

import java.util.UUID;

import com.wuxiamate.room.enums.RoomCategory;

/** Public directory card, limited to information visible before joining. */
public record RoomSummary(UUID id, String name, RoomCategory category, int goalMinutes, int capacity,
		String description, boolean passwordProtected, int memberCount, int studyingCount, boolean member) {
}
