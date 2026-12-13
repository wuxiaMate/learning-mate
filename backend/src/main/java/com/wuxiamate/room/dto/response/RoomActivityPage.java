package com.wuxiamate.room.dto.response;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record RoomActivityPage(List<Item> items, UUID nextBeforeId) {
	public record Item(UUID id, String type, String nickname, Instant occurredAt) {
	}
}
