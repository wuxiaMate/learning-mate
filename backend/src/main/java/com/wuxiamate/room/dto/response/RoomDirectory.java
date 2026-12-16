package com.wuxiamate.room.dto.response;

import java.util.List;
import java.util.UUID;

/** 공개 수련방 목록 */
public record RoomDirectory(List<RoomSummary> rooms, int totalCount, UUID activeRoomId) {
}
