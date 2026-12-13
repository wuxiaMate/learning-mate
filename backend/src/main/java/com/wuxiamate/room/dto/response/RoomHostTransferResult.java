package com.wuxiamate.room.dto.response;

import java.util.UUID;

public record RoomHostTransferResult(UUID memberId, int version) {
}
