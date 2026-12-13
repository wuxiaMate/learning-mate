package com.wuxiamate.room.dto.response;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record RoomNoticeBoard(RoomSummary room, String nicknameRule, String hostNickname, boolean owned, UUID myMemberId,
		List<Notice> notices) {
	public record Notice(UUID id, String author, String text, boolean pinned, Instant createdAt, int version,
			List<Reply> replies) {
	}

	public record Reply(UUID id, UUID noticeId, boolean mine, String author, String text, Instant createdAt) {
	}
}
