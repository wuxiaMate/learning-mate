# RoomNoticeService.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/service/RoomNoticeService.java) · [전체 변경 기록](../README.md)

공지·답변을 조회하고 작성·고정·삭제 권한과 버전을 확인한다. 공지 입력 3종과 게시판 응답을 분리했다.

이전 위치는 `backend/src/main/java/com/wuxiamate/room/RoomNoticeService.java`이다.

```java
// 수정 — 패키지와 참조 경로 반영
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
	// ... 기존 구현 생략
	private final RoomDao roomDao;
	// ... 기존 구현 생략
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
	// ... 기존 구현 생략
}
```

## 선언부 주석 보완

선언 앞에서 역할과 처리 순서를 확인할 수 있도록 정리했다. 실행 로직은 유지했다.

```java
// 추가 · 선언부에서 처리 순서와 적용 조건 안내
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
// … 기존 구현 생략
```
