package com.wuxiamate.room;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.time.AppTime;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class RoomSnapshotService {
	private final RoomDao roomDao;
	private final AppTime appTime;
	private final RoomPresence roomPresence;

	@Transactional(readOnly = true)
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
		var seats = roomDao.listSeats(roomId, userId, today.from(), today.to()).stream()
				.map(seat -> seat.state() != RoomSnapshot.State.OFFLINE && disconnecting.contains(seat.id())
						? seat.disconnecting() : seat)
				.toList();
		String hostNickname = seats.stream().filter(RoomSnapshot.Seat::host)
				.map(RoomSnapshot.Seat::nickname).findFirst().orElse("");
		int studying = (int) seats.stream().filter(seat -> seat.state() == RoomSnapshot.State.STUDYING).count();
		int achieved = (int) seats.stream().filter(seat -> seat.todaySeconds() >= summary.goalMinutes() * 60L).count();
		return new RoomSnapshot(summary, room.version(), hostNickname, room.nicknameRule(), roomDao.findPinnedNotice(roomId).orElse(null),
				studying, achieved, seats);
	}

	private static BusinessException notFound() {
		return new BusinessException(ErrorCode.NOT_FOUND);
	}
}
