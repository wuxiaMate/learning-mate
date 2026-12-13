package com.wuxiamate.room.dto.response;

import java.util.UUID;

/** 방장 위임 후 방 상태 */
public record RoomHostTransferResult(UUID memberId, int version) {
}
