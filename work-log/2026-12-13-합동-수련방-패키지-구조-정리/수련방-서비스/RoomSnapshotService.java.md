# RoomSnapshotService.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/service/RoomSnapshotService.java) · [전체 변경 기록](../README.md)

자리별 순공과 참여 상태를 합산해 화면 정보를 만든다. 연결 상태는 웹소켓 패키지에서 가져온다.

이전 위치는 `backend/src/main/java/com/wuxiamate/room/RoomSnapshotService.java`이다.

```java
// 수정 — 패키지와 참조 경로 반영
package com.wuxiamate.room.service;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.focus.calculator.SessionTimeCalculator;
import com.wuxiamate.focus.dto.SessionEvent;
import com.wuxiamate.focus.enums.SessionState;
import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.room.dao.RoomDao;
import com.wuxiamate.room.dto.response.RoomSnapshot;
import com.wuxiamate.room.dto.response.RoomSummary;
import com.wuxiamate.room.websocket.RoomPresence;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class RoomSnapshotService {
	// ... 기존 구현 생략
	private final RoomDao roomDao;
	private final RoomPresence roomPresence;
	// ... 기존 구현 생략
	public RoomSnapshot snapshot(UUID roomId, UUID userId) {
		var presence = roomDao.findActiveParticipation(userId)
				.filter(current -> roomId.equals(current.roomId()))
				.orElseThrow(RoomSnapshotService::notFound);
		var summary = roomDao.findSummary(presence.roomId(), userId)
				.filter(RoomSummary::member)
				.orElseThrow(RoomSnapshotService::notFound);
		var room = roomDao.findRoom(roomId).orElseThrow(RoomSnapshotService::notFound);
		var today = appTime.dayRange(appTime.today());
		var disconnecting = roomPresence.disconnecting(roomId);
		var now = appTime.now();
		var active = roomDao.listLiveSessions(roomId).stream()
				.collect(Collectors.toMap(RoomDao.LiveSession::memberId, session -> session));
		Map<UUID, List<SessionEvent>> events = active.isEmpty() ? Map.of() : roomDao.listLiveEvents(roomId).stream()
				.collect(Collectors.groupingBy(SessionEvent::getSessionId));
		var seats = roomDao.listSeats(roomId, userId, today.from(), today.to()).stream()
				.map(seat -> liveSeat(seat, active.get(seat.id()), events, today.from(), now))
				.map(seat -> seat.state() != RoomSnapshot.State.OFFLINE && disconnecting.contains(seat.id())
						? seat.disconnecting() : seat)
				.sorted(Comparator.comparing(RoomSnapshot.Seat::state)
						.thenComparing(Comparator.comparingLong(RoomSnapshot.Seat::todaySeconds).reversed()))
				.toList();
		String hostNickname = seats.stream().filter(RoomSnapshot.Seat::host)
				.map(RoomSnapshot.Seat::nickname).findFirst().orElse("");
		int studying = (int) seats.stream().filter(seat -> seat.state() == RoomSnapshot.State.STUDYING).count();
		int achieved = (int) seats.stream().filter(seat -> seat.todaySeconds() >= summary.goalMinutes() * 60L).count();
		return new RoomSnapshot(summary, room.version(), hostNickname, room.nicknameRule(), roomDao.findPinnedNotice(roomId).orElse(null),
				roomDao.findLatestNotice(roomId).orElse(null), studying, achieved, seats);
	}
	// ... 기존 구현 생략
}
```
