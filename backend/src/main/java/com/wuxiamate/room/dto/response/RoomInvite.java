package com.wuxiamate.room.dto.response;

import java.time.Instant;

/** 초대 코드와 만료 시각 */
public record RoomInvite(String code, Instant expiresAt) {
}
