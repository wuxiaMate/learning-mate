package com.wuxiamate.room.websocket;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.room.dao.RoomDao;
import com.wuxiamate.user.dao.UserDao;

/** 소켓 재접속 유예 시간과 참여 종료 관리 */
@Component
public class RoomPresence {
	private static final long GRACE_SECONDS = 120;

	private final RoomDao roomDao;
	private final UserDao userDao;
	private final AppTime appTime;
	private final TransactionTemplate transaction;
	private final Instant recoveryGraceUntil;
	private final Map<UUID, Connection> connections = new ConcurrentHashMap<>();

	/** 1. 영속 참여 기록 복구를 위해 시작 직후 120초의 재연결 유예 설정 */
	public RoomPresence(RoomDao roomDao, UserDao userDao, AppTime appTime, TransactionTemplate transaction) {
		this.roomDao = roomDao;
		this.userDao = userDao;
		this.appTime = appTime;
		this.transaction = transaction;
		this.recoveryGraceUntil = appTime.now().plusSeconds(GRACE_SECONDS);
	}

	// ------------------------------------------------------------
	// 1. 연결 등록과 재접속
	// ------------------------------------------------------------

	/**
	 * 1. 기존 기한이 지났다면 참여 종료 후 연결 거부
	 * 2. 기한 내 재연결은 활동만 기록하고 동일 입장에 새 소켓 등록
	 */
	synchronized boolean attach(RoomSignalHandler.Identity identity, UUID memberId, String socketId) {
		Instant now = now();
		UUID id = identity.participationId();
		var previous = connections.get(id);
		if (previous != null && previous.deadline() != null) {
			if (!now.isBefore(previous.deadline())) {
				expire(previous.entry(), now);
				connections.remove(id);
				return false;
			}
			roomDao.insertActivity(UUID.randomUUID(), identity.roomId(), identity.userId(), "RECONNECTED", now);
		}
		var entry = new RoomDao.EntryRef(id, identity.roomId(), identity.userId());
		connections.put(id, new Connection(entry, memberId, socketId, null));
		return true;
	}

	/**
	 * 1. 이미 교체되거나 대기 중인 소켓이면 무시
	 * 2. 현재 입장에 120초 뒤 만료 시각 설정
	 */
	synchronized void detach(UUID participationId, String socketId) {
		var current = connections.get(participationId);
		if (current == null || !current.socketId().equals(socketId) || current.deadline() != null) return;
		connections.put(participationId,
				new Connection(current.entry(), current.memberId(), socketId, now().plusSeconds(GRACE_SECONDS)));
	}

	/** 1. 탈퇴 사용자의 소켓 연결 추적 정보 제거 */
	synchronized void forgetUser(UUID userId) {
		connections.values().removeIf(connection -> userId.equals(connection.entry().userId()));
	}

	/** 1. 같은 방에서 재접속 유예 중인 멤버 식별자 반환 */
	public List<UUID> disconnecting(UUID roomId) {
		return connections.values().stream()
				.filter(connection -> connection.deadline() != null && connection.entry().roomId().equals(roomId))
				.map(Connection::memberId).toList();
	}

	// ------------------------------------------------------------
	// 2. 참여 만료 처리
	// ------------------------------------------------------------

	/** 1. 같은 방의 이전 참여가 재접속 기한을 넘긴 경우에만 종료 */
	public synchronized void expireBeforeJoining(UUID roomId, UUID userId) {
		roomDao.findActiveParticipation(userId).filter(entry -> roomId.equals(entry.roomId()))
				.map(entry -> connections.get(entry.id())).filter(connection -> connection.deadline() != null)
				.ifPresent(connection -> {
					Instant now = now();
					if (!now.isBefore(connection.deadline())) {
						expire(connection.entry(), now);
						connections.remove(connection.entry().id());
					}
				});
	}

	/**
	 * 1. 기한을 넘긴 연결을 만료 처리하고 변경된 방 수집
	 * 2. 재시작 직후 유예가 끝나면 연결 정보가 없는 오래된 참여도 종료
	 */
	synchronized Set<UUID> expireDue() {
		Instant now = now();
		Set<UUID> changedRooms = new HashSet<>();
		var entries = connections.values().iterator();
		while (entries.hasNext()) {
			var connection = entries.next();
			if (connection.deadline() != null && !now.isBefore(connection.deadline())) {
				expire(connection.entry(), now);
				entries.remove();
				changedRooms.add(connection.entry().roomId());
			}
		}

		if (!now.isBefore(recoveryGraceUntil)) {
			for (var entry : roomDao.findEntriesOlderThan(now.minusSeconds(GRACE_SECONDS))) {
				if (!connections.containsKey(entry.id()) && expire(entry, now)) changedRooms.add(entry.roomId());
			}
		}
		return changedRooms;
	}

	/**
	 * 1. 사용자와 방 잠금 실패 또는 이미 끝난 참여면 false
	 * 2. 연결 끊김으로 종료한 경우 활동 기록 후 true 반환
	 */
	private boolean expire(RoomDao.EntryRef entry, Instant now) {
		return Boolean.TRUE.equals(transaction.execute(status -> {
			if (userDao.findByIdForUpdate(entry.userId()).isEmpty() || roomDao.lockRoom(entry.roomId()).isEmpty()) return false;
			if (roomDao.endParticipation(entry.id(), "DISCONNECTED", now) != 1) return false;
			roomDao.insertActivity(UUID.randomUUID(), entry.roomId(), entry.userId(), "DISCONNECTED", now);
			return true;
		}));
	}

	/** 1. 저장 정밀도에 맞춰 서버 시각을 마이크로초로 절사 */
	private Instant now() {
		return appTime.now().truncatedTo(ChronoUnit.MICROS);
	}

	/** 입장별 현재 소켓과 재접속 기한 */
	private record Connection(RoomDao.EntryRef entry, UUID memberId, String socketId, Instant deadline) {
	}
}
