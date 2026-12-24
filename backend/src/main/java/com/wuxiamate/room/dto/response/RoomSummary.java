package com.wuxiamate.room.dto.response;

import java.util.UUID;

import com.wuxiamate.room.enums.RoomCategory;

/** 입장 전에 공개 가능한 수련방 요약 */
public record RoomSummary(UUID id, String name, RoomCategory category, int goalMinutes, int capacity,
		String description, boolean passwordProtected, int memberCount, int studyingCount, boolean member) {
}
