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
import com.wuxiamate.presence.AppPresence;
import com.wuxiamate.room.dao.RoomDao;
import com.wuxiamate.room.dto.response.RoomSnapshot;
import com.wuxiamate.room.dto.response.RoomSummary;
import com.wuxiamate.room.websocket.RoomPresence;

import lombok.RequiredArgsConstructor;

/** 수련방 멤버별 접속 상태와 수련 경과 조회 */
@Service
@RequiredArgsConstructor
public class RoomSnapshotService {
	private final RoomDao roomDao;
	private final AppTime appTime;
	private final RoomPresence roomPresence;
	private final AppPresence appPresence;

	// ------------------------------------------------------------
	// 1. 좌석 현황 조회
	// ------------------------------------------------------------

	/**
	 * 1. 방과 열람 자격 확인, 접근 불가 시 NOT_FOUND
	 * 2. 좌석과 진행 수련·이벤트를 일괄 조회해 접속 상태와 수련 경과 합성
	 * 3. 방에 없는 멤버는 앱 접속 여부로 ONLINE과 OFFLINE 구분
	 * 4. 방 정보와 고정 공지 및 좌석 현황 반환
	 */
	@Transactional(readOnly = true)
	public RoomSnapshot snapshot(UUID roomId, UUID userId) {
		if (roomDao.findActiveParticipation(roomId, userId).isEmpty()) throw notFound();
		var summary = roomDao.findSummary(roomId, userId)
				.filter(RoomSummary::member)
				.orElseThrow(RoomSnapshotService::notFound);
		var room = roomDao.findRoom(roomId).orElseThrow(RoomSnapshotService::notFound);
		var today = appTime.dayRange(appTime.today());
		var disconnecting = roomPresence.disconnecting(roomId);
		var online = roomDao.listMemberUsers(roomId).stream().filter(member -> appPresence.isOnline(member.userId()))
				.map(RoomDao.MemberUser::memberId).collect(Collectors.toSet());
		var now = appTime.now();
		var active = roomDao.listLiveSessions(roomId).stream()
				.collect(Collectors.toMap(RoomDao.LiveSession::memberId, session -> session));
		Map<UUID, List<SessionEvent>> events = active.isEmpty() ? Map.of() : roomDao.listLiveEvents(roomId).stream()
				.collect(Collectors.groupingBy(SessionEvent::getSessionId));
		var seats = roomDao.listSeats(roomId, userId, today.from(), today.to()).stream()
				.map(seat -> liveSeat(seat, active.get(seat.id()), events, today.from(), now))
				.map(seat -> seat.state() != RoomSnapshot.State.OFFLINE && disconnecting.contains(seat.id())
						? seat.disconnecting() : seat)
				.map(seat -> seat.state() == RoomSnapshot.State.OFFLINE && online.contains(seat.id()) ? seat.online() : seat)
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

	/** 1. 요청 리소스가 없거나 열람할 수 없을 때 사용할 NOT_FOUND 예외 생성 */
	private static BusinessException notFound() {
		return new BusinessException(ErrorCode.NOT_FOUND);
	}
}
