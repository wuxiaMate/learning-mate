# RoomAdmission.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/service/RoomAdmission.java) · [전체 변경 기록](../README.md)

입장 준비, 비밀번호·정원 확인, 참여 기록 저장과 자리 갱신을 담당한다.

이전 위치는 `backend/src/main/java/com/wuxiamate/room/RoomAdmission.java`이다.

```java
// 수정 — 패키지와 참조 경로 반영
package com.wuxiamate.room.service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.regex.Pattern;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.room.dao.RoomDao;
import com.wuxiamate.room.dto.RoomSeatChoice;
import com.wuxiamate.room.dto.request.RoomJoinRequest;
import com.wuxiamate.room.dto.request.RoomSeatUpdateRequest;
import com.wuxiamate.room.dto.response.RoomEntry;
import com.wuxiamate.user.dao.UserDao;
import com.wuxiamate.user.dto.User;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class RoomAdmission {
	// ... 기존 구현 생략
	private final RoomDao roomDao;
	// ... 기존 구현 생략
	public RoomEntry.Participation join(UUID roomId, UUID userId, RoomJoinRequest request) {
		User user = userDao.findByIdForUpdate(userId)
				.filter(account -> account.getStatus() == User.Status.ACTIVE)
				.orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHENTICATED));
		var room = open(roomDao.lockRoom(roomId).orElseThrow(RoomAdmission::notFound));
		var active = roomDao.findActiveParticipation(userId);
		if (active.isPresent()) {
			var participation = active.get();
			if (!roomId.equals(participation.roomId())) {
				throw new BusinessException(ErrorCode.ROOM_ALREADY_PRESENT);
			}
			var saved = entry(room, userId);
			if (saved.member() == null) {
				throw new BusinessException(ErrorCode.ROOM_ALREADY_PRESENT);
			}
			var display = participation.videoConsentedAt() != null && Boolean.TRUE.equals(request.videoAgreed())
					? saved.member().displayMode() : RoomSeatChoice.Mode.PET;
			return new RoomEntry.Participation(participation.id(), saved, display);
		}

		var member = roomDao.findMember(roomId, userId).orElse(null);
		var now = appTime.now().truncatedTo(ChronoUnit.MICROS);
		var choice = request.seatChoice();
		if (member == null) {
			if (roomDao.countMembers(roomId) >= room.capacity()) {
				throw new BusinessException(ErrorCode.ROOM_FULL);
			}
			checkPassword(room, userId, request.password(), now);
		}
		Instant consentedAt = choice.consentedAt(now);
		UUID memberId;
		if (member == null) {
			memberId = UUID.randomUUID();
			saveMember(roomId, userId, memberId, nickname(request.nickname(), user.getNickname()), request, choice, now);
			roomDao.insertActivity(UUID.randomUUID(), roomId, userId, "MEMBER_JOINED", now);
		} else {
			memberId = member.id();
			if (request.specifiesSeat()) {
				writeSeat(member, nickname(request.nickname(), member.nickname()), request.statusMessage(), choice, now);
			}
			roomDao.touchMember(memberId, now);
		}

		boolean reconnecting = roomDao.findLastLeaveReason(roomId, userId).filter("DISCONNECTED"::equals).isPresent();
		UUID participationId = UUID.randomUUID();
		roomDao.insertParticipation(participationId, roomId, userId, memberId, consentedAt, now);
		roomDao.insertActivity(UUID.randomUUID(), roomId, userId, "JOINED", now);
		if (reconnecting) roomDao.insertActivity(UUID.randomUUID(), roomId, userId, "RECONNECTED", now);
		return new RoomEntry.Participation(participationId, entry(room, userId), choice.displayMode());
	}
	// ... 기존 구현 생략
}
```
