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

/** 공지와 답글 관리 및 버전 확인 */
@Service
@RequiredArgsConstructor
public class RoomNoticeService {
	private final RoomDao roomDao;
	private final AppTime appTime;
	private final UserDao userDao;

	// ------------------------------------------------------------
	// 1. 공지 열람과 작성
	// ------------------------------------------------------------

	/**
	 * 1. 멤버십·방·요약 확인, 누락 시 NOT_FOUND
	 * 2. 공지별 답글과 관리 권한을 조합한 게시판 반환
	 */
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

	/** 1. 지정 주소에 등록 요청 후 예상 상태 검사 */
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

	// ------------------------------------------------------------
	// 2. 고정과 삭제
	// ------------------------------------------------------------

	/**
	 * 1. 방장과 공지 버전 검사 후 고정 여부 변경, 충돌 시 CONCURRENT_MODIFICATION
	 * 2. 게시판 재조회
	 */
	@Transactional
	public RoomNoticeBoard pin(UUID roomId, UUID userId, UUID noticeId, RoomNoticePinRequest request) {
		lockHost(roomId, userId);
		verifyVersion(roomId, noticeId, request.version());
		roomDao.updateNoticePin(noticeId, request.pinned(), appTime.now());
		return board(roomId, userId);
	}

	/** 1. 방장과 공지 버전 확인 후 공지를 숨기고 게시판 반환, 버전 충돌 시 CONCURRENT_MODIFICATION */
	@Transactional
	public RoomNoticeBoard delete(UUID roomId, UUID userId, UUID noticeId, int version) {
		lockHost(roomId, userId);
		verifyVersion(roomId, noticeId, version);
		roomDao.hideNotice(noticeId, appTime.now());
		return board(roomId, userId);
	}

	// ------------------------------------------------------------
	// 3. 답글 작성과 삭제
	// ------------------------------------------------------------

	/**
	 * 1. 열린 방 멤버와 대상 공지를 확인하고 누락 시 NOT_FOUND
	 * 2. 답글 저장 후 게시판 재조회
	 */
	@Transactional
	public RoomNoticeBoard reply(UUID roomId, UUID userId, UUID noticeId, RoomReplyRequest request) {
		lockOpenRoom(roomId);
		var member = roomDao.findMember(roomId, userId).orElseThrow(RoomNoticeService::notFound);
		roomDao.findNoticeVersion(roomId, noticeId).orElseThrow(RoomNoticeService::notFound);
		roomDao.insertNoticeReply(UUID.randomUUID(), noticeId, member.id(), request.text().strip(), appTime.now());
		return board(roomId, userId);
	}

	/**
	 * 1. 멤버십과 답글 소속 확인 후 삭제 권한이 없으면 ROOM_REPLY_DELETE_FORBIDDEN
	 * 2. 답글을 숨기고 게시판 재조회
	 */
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

	// ------------------------------------------------------------
	// 4. 방 권한과 버전 검사
	// ------------------------------------------------------------

	/** 1. 열린 방 잠금, 조회 실패 시 NOT_FOUND */
	private RoomDao.RoomRow lockOpenRoom(UUID roomId) {
		return roomDao.lockRoom(roomId).filter(room -> "OPEN".equals(room.status()))
				.orElseThrow(RoomNoticeService::notFound);
	}

	/** 1. 방 잠금 후 멤버십과 방장 권한 확인, 권한 미달은 ROOM_HOST_REQUIRED */
	private RoomEntry.Member lockHost(UUID roomId, UUID userId) {
		var room = roomDao.lockRoom(roomId).orElseThrow(RoomNoticeService::notFound);
		var member = roomDao.findMember(roomId, userId).orElseThrow(RoomNoticeService::notFound);
		RoomAdministration.requireHost(room, userId);
		return member;
	}

	/** 1. 공지 부재는 NOT_FOUND, 요청 버전과 다르면 CONCURRENT_MODIFICATION */
	private void verifyVersion(UUID roomId, UUID noticeId, int expected) {
		int version = roomDao.findNoticeVersion(roomId, noticeId).orElseThrow(RoomNoticeService::notFound);
		if (version != expected) throw new BusinessException(ErrorCode.CONCURRENT_MODIFICATION);
	}

	/** 1. 요청 리소스가 없거나 열람할 수 없을 때 사용할 NOT_FOUND 예외 생성 */
	private static BusinessException notFound() {
		return new BusinessException(ErrorCode.NOT_FOUND);
	}
}
