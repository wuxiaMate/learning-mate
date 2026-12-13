package com.wuxiamate.room.service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.room.dao.RoomDao;
import com.wuxiamate.room.dto.request.RoomNoticePinRequest;
import com.wuxiamate.room.dto.request.RoomNoticeRequest;
import com.wuxiamate.room.dto.request.RoomReplyRequest;
import com.wuxiamate.room.dto.response.RoomEntry;
import com.wuxiamate.room.dto.response.RoomNoticeBoard;
import com.wuxiamate.user.dao.UserDao;
import com.wuxiamate.user.dto.User;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class RoomNoticeService {
	private final RoomDao roomDao;
	private final AppTime appTime;
	private final UserDao userDao;

	@Transactional(readOnly = true)
	public RoomNoticeBoard board(UUID roomId, UUID userId) {
		var member = roomDao.findMember(roomId, userId).orElseThrow(RoomNoticeService::notFound);
		var room = roomDao.findRoom(roomId).orElseThrow(RoomNoticeService::notFound);
		var summary = roomDao.findSummary(roomId, userId).orElseThrow(RoomNoticeService::notFound);
		String hostNickname = roomDao.findMember(roomId, room.hostId()).map(RoomEntry.Member::nickname).orElse(null);
		var replies = roomDao.listNoticeReplies(roomId, userId).stream()
				.collect(Collectors.groupingBy(RoomNoticeBoard.Reply::noticeId));
		var notices = roomDao.listNotices(roomId).stream()
				.map(item -> new RoomNoticeBoard.Notice(item.id(), item.author(), item.text(), item.pinned(), item.createdAt(),
						item.version(), replies.getOrDefault(item.id(), List.of())))
				.toList();
		return new RoomNoticeBoard(summary, room.nicknameRule(), hostNickname, userId.equals(room.hostId()), member.id(), notices);
	}

	@Transactional
	public RoomNoticeBoard post(UUID roomId, UUID userId, RoomNoticeRequest request) {
		userDao.findByIdForUpdate(userId).filter(user -> user.getStatus() == User.Status.ACTIVE)
				.orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHENTICATED));
		var member = lockHost(roomId, userId);
		Instant now = appTime.now().truncatedTo(ChronoUnit.MICROS);
		roomDao.insertNotice(UUID.randomUUID(), roomId, member.id(), request.text().strip(), false, now);
		roomDao.insertActivity(UUID.randomUUID(), roomId, userId, "NOTICE_POSTED", now);
		return board(roomId, userId);
	}

	@Transactional
	public RoomNoticeBoard pin(UUID roomId, UUID userId, UUID noticeId, RoomNoticePinRequest request) {
		lockHost(roomId, userId);
		verifyVersion(roomId, noticeId, request.version());
		roomDao.updateNoticePin(noticeId, request.pinned(), appTime.now());
		return board(roomId, userId);
	}

	@Transactional
	public RoomNoticeBoard delete(UUID roomId, UUID userId, UUID noticeId, int version) {
		lockHost(roomId, userId);
		verifyVersion(roomId, noticeId, version);
		roomDao.hideNotice(noticeId, appTime.now());
		return board(roomId, userId);
	}

	@Transactional
	public RoomNoticeBoard reply(UUID roomId, UUID userId, UUID noticeId, RoomReplyRequest request) {
		lockOpenRoom(roomId);
		var member = roomDao.findMember(roomId, userId).orElseThrow(RoomNoticeService::notFound);
		roomDao.findNoticeVersion(roomId, noticeId).orElseThrow(RoomNoticeService::notFound);
		roomDao.insertNoticeReply(UUID.randomUUID(), noticeId, member.id(), request.text().strip(), appTime.now());
		return board(roomId, userId);
	}

	@Transactional
	public RoomNoticeBoard deleteReply(UUID roomId, UUID userId, UUID noticeId, UUID replyId) {
		var room = lockOpenRoom(roomId);
		roomDao.findMember(roomId, userId).orElseThrow(RoomNoticeService::notFound);
		var reply = roomDao.findReplyAuthor(roomId, noticeId, replyId).orElseThrow(RoomNoticeService::notFound);
		if (!userId.equals(room.hostId()) && !userId.equals(reply.authorUserId())) {
			throw new BusinessException(ErrorCode.ROOM_REPLY_DELETE_FORBIDDEN);
		}
		roomDao.hideNoticeReply(reply.id(), appTime.now());
		return board(roomId, userId);
	}

	private RoomDao.RoomRow lockOpenRoom(UUID roomId) {
		return roomDao.lockRoom(roomId).filter(room -> "OPEN".equals(room.status()))
				.orElseThrow(RoomNoticeService::notFound);
	}

	private RoomEntry.Member lockHost(UUID roomId, UUID userId) {
		var room = roomDao.lockRoom(roomId).orElseThrow(RoomNoticeService::notFound);
		var member = roomDao.findMember(roomId, userId).orElseThrow(RoomNoticeService::notFound);
		RoomAdministration.requireHost(room, userId);
		return member;
	}

	private void verifyVersion(UUID roomId, UUID noticeId, int expected) {
		int version = roomDao.findNoticeVersion(roomId, noticeId).orElseThrow(RoomNoticeService::notFound);
		if (version != expected) throw new BusinessException(ErrorCode.CONCURRENT_MODIFICATION);
	}

	private static BusinessException notFound() {
		return new BusinessException(ErrorCode.NOT_FOUND);
	}
}
