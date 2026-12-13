package com.wuxiamate.room.dto.response;

import java.time.Instant;

public record RoomInvite(String code, Instant expiresAt) {
}
