package com.wuxiamate.room.dto.response;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** 활동 내역과 다음 조회 기준점 */
public record RoomActivityPage(List<Item> items, UUID nextBeforeId) {
	/** 활동 사건 한 건 */
	public record Item(UUID id, String type, String nickname, Instant occurredAt) {
	}
}
