package com.wuxiamate.room;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class RoomNoticeService {
	private final RoomDao roomDao;

	@Transactional(readOnly = true)
	public Board board(UUID roomId, UUID userId) {
		var member = roomDao.findMember(roomId, userId).orElseThrow(RoomNoticeService::notFound);
		var room = roomDao.findRoom(roomId).orElseThrow(RoomNoticeService::notFound);
		var summary = roomDao.findSummary(roomId, userId).orElseThrow(RoomNoticeService::notFound);
		String hostNickname = roomDao.findMember(roomId, room.hostId()).map(RoomEntry.Member::nickname).orElse(null);
		var replies = roomDao.listNoticeReplies(roomId).stream()
				.collect(Collectors.groupingBy(Reply::noticeId));
		var notices = roomDao.listNotices(roomId).stream()
				.map(item -> new Notice(item.id(), item.author(), item.text(), item.pinned(), item.createdAt(),
						item.version(), replies.getOrDefault(item.id(), List.of())))
				.toList();
		return new Board(summary, room.nicknameRule(), hostNickname, userId.equals(room.hostId()), member.id(), notices);
	}

	private static BusinessException notFound() {
		return new BusinessException(ErrorCode.NOT_FOUND);
	}

	public record Board(RoomSummary room, String nicknameRule, String hostNickname, boolean owned, UUID myMemberId,
			List<Notice> notices) {
	}

	public record Notice(UUID id, String author, String text, boolean pinned, Instant createdAt, int version,
			List<Reply> replies) {
	}

	public record NoticeRow(UUID id, String author, String text, boolean pinned, Instant createdAt, int version) {
	}

	public record Reply(UUID id, UUID noticeId, UUID authorMemberId, String author, String text, Instant createdAt) {
	}
}
