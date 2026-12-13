package com.wuxiamate.room.dto.response;

import java.util.List;
import java.util.UUID;

public record RoomDirectory(List<RoomSummary> rooms, int totalCount, UUID activeRoomId) {
}
