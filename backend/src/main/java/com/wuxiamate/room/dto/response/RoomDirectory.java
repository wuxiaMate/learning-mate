package com.wuxiamate.room.dto.response;

import java.util.List;
import java.util.UUID;

/** 수련방 목록과 회원이 지금 입장해 있는 방 */
public record RoomDirectory(List<RoomSummary> rooms, int totalCount, List<UUID> activeRoomIds) {
}
