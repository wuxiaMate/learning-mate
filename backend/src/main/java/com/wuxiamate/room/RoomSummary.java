package com.wuxiamate.room;

import java.util.UUID;

/** Public directory card, limited to information visible before joining. */
public record RoomSummary(UUID id, String name, RoomCategory category, int goalMinutes, int capacity,
		String description, boolean passwordProtected, int memberCount, int studyingCount, boolean member) {
}
