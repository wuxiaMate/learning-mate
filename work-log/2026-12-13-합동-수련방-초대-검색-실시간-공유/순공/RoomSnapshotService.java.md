# RoomSnapshotService.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomSnapshotService.java)

종료된 구간에 진행 중인 집중 구간을 더한다. 한국 시각 자정을 경계로 자르고 상태와 누적 순공 순으로 정렬한다.

## 주요 구현

```java
package com.wuxiamate.room;

// 수정
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
// 수정
import java.util.stream.Collectors;

import com.wuxiamate.focus.calculator.SessionTimeCalculator;
import com.wuxiamate.focus.dto.SessionEvent;
import com.wuxiamate.focus.enums.SessionState;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.time.AppTime;
// 기존 구현 생략
import lombok.RequiredArgsConstructor;
// 기존 구현 생략
@Service
@RequiredArgsConstructor
public class RoomSnapshotService {
// 기존 구현 생략
	public RoomSnapshot snapshot(UUID roomId, UUID userId) {
		var presence = roomDao.findActiveParticipation(userId)
				.filter(current -> roomId.equals(current.roomId()))
// 기존 구현 생략
				.orElseThrow(RoomSnapshotService::notFound);
		var room = roomDao.findRoom(roomId).orElseThrow(RoomSnapshotService::notFound);
		var today = appTime.dayRange(appTime.today());
		var disconnecting = roomPresence.disconnecting(roomId);
// 수정
		var now = appTime.now();
		var active = roomDao.listLiveSessions(roomId).stream()
				.collect(Collectors.toMap(RoomDao.LiveSession::memberId, session -> session));
		Map<UUID, List<SessionEvent>> events = active.isEmpty() ? Map.of() : roomDao.listLiveEvents(roomId).stream()
				.collect(Collectors.groupingBy(SessionEvent::getSessionId));
		var seats = roomDao.listSeats(roomId, userId, today.from(), today.to()).stream()
// 수정
				.map(seat -> liveSeat(seat, active.get(seat.id()), events, today.from(), now))
				.map(seat -> seat.state() != RoomSnapshot.State.OFFLINE && disconnecting.contains(seat.id())
						? seat.disconnecting() : seat)
// 수정
				.sorted(Comparator.comparing(RoomSnapshot.Seat::state)
						.thenComparing(Comparator.comparingLong(RoomSnapshot.Seat::todaySeconds).reversed()))
				.toList();
		String hostNickname = seats.stream().filter(RoomSnapshot.Seat::host)
				.map(RoomSnapshot.Seat::nickname).findFirst().orElse("");
		int studying = (int) seats.stream().filter(seat -> seat.state() == RoomSnapshot.State.STUDYING).count();
		int achieved = (int) seats.stream().filter(seat -> seat.todaySeconds() >= summary.goalMinutes() * 60L).count();
		return new RoomSnapshot(summary, room.version(), hostNickname, room.nicknameRule(), roomDao.findPinnedNotice(roomId).orElse(null),
// 수정
				roomDao.findLatestNotice(roomId).orElse(null), studying, achieved, seats);
	}

	/**
	 * 1. 진행 중인 수련의 이벤트를 출관 정산과 같은 기준으로 계산
	 * 2. 한국 시각 자정 이후의 집중 구간만 합산하고 통신 공백은 마지막 응답까지만 반영
	 */
	private RoomSnapshot.Seat liveSeat(RoomSnapshot.Seat seat, RoomDao.LiveSession active,
			Map<UUID, List<SessionEvent>> events, Instant midnight, Instant now) {
		if (active == null) return seat;
		var history = events.getOrDefault(active.sessionId(), List.of());
		if (history.isEmpty()) return seat;
		boolean stale = SessionTimeCalculator.hasConnectionGap(active.lastSeenAt(), now);
		Instant through = stale ? active.lastSeenAt() : now;
		long seconds = SessionTimeCalculator.calculate(history, through).segments().stream()
				.filter(segment -> segment.state() == SessionState.FOCUS && segment.endedAt().isAfter(midnight))
				.mapToLong(segment -> segment.endedAt().getEpochSecond()
						- Math.max(midnight.getEpochSecond(), segment.startedAt().getEpochSecond()))
				.sum();
		return new RoomSnapshot.Seat(seat.id(), seat.nickname(), seat.statusMessage(), seat.host(), seat.me(),
				seat.displayMode(), seat.petLook(), seat.todaySeconds() + seconds,
				stale ? RoomSnapshot.State.AWAY : seat.state(), seat.version());
	}

	private static BusinessException notFound() {
		return new BusinessException(ErrorCode.NOT_FOUND);
// 기존 구현 생략
}
```
