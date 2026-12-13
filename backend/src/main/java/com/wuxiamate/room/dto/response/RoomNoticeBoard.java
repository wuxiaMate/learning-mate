package com.wuxiamate.room.dto.response;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** 공지 목록과 작성·관리 권한 */
public record RoomNoticeBoard(RoomSummary room, String nicknameRule, String hostNickname, boolean owned, UUID myMemberId,
		List<Notice> notices) {
	/** 공지 본문과 고정 상태 및 답글 */
	public record Notice(UUID id, String author, String text, boolean pinned, Instant createdAt, int version,
			List<Reply> replies) {
	}

	/** 공지 답글과 작성자 정보 */
	public record Reply(UUID id, UUID noticeId, boolean mine, String author, String text, Instant createdAt) {
	}
}
