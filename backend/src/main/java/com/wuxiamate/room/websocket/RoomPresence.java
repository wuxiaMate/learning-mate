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

@Component
public class RoomPresence {
	private static final long GRACE_SECONDS = 120;

	private final RoomDao roomDao;
	private final UserDao userDao;
	private final AppTime appTime;
	private final TransactionTemplate transaction;
	private final Instant recoveryGraceUntil;
	private final Map<UUID, Connection> connections = new ConcurrentHashMap<>();

	public RoomPresence(RoomDao roomDao, UserDao userDao, AppTime appTime, TransactionTemplate transaction) {
		this.roomDao = roomDao;
		this.userDao = userDao;
		this.appTime = appTime;
		this.transaction = transaction;
		this.recoveryGraceUntil = appTime.now().plusSeconds(GRACE_SECONDS);
	}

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

	synchronized void detach(UUID participationId, String socketId) {
		var current = connections.get(participationId);
		if (current == null || !current.socketId().equals(socketId) || current.deadline() != null) return;
		connections.put(participationId,
				new Connection(current.entry(), current.memberId(), socketId, now().plusSeconds(GRACE_SECONDS)));
	}

	synchronized void forgetUser(UUID userId) {
		connections.values().removeIf(connection -> userId.equals(connection.entry().userId()));
	}

	public List<UUID> disconnecting(UUID roomId) {
		return connections.values().stream()
				.filter(connection -> connection.deadline() != null && connection.entry().roomId().equals(roomId))
				.map(Connection::memberId).toList();
	}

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
		// After restart, give previously connected clients a full window to attach again.
		if (!now.isBefore(recoveryGraceUntil)) {
			for (var entry : roomDao.findEntriesOlderThan(now.minusSeconds(GRACE_SECONDS))) {
				if (!connections.containsKey(entry.id()) && expire(entry, now)) changedRooms.add(entry.roomId());
			}
		}
		return changedRooms;
	}

	private boolean expire(RoomDao.EntryRef entry, Instant now) {
		return Boolean.TRUE.equals(transaction.execute(status -> {
			if (userDao.findByIdForUpdate(entry.userId()).isEmpty() || roomDao.lockRoom(entry.roomId()).isEmpty()) return false;
			if (roomDao.endParticipation(entry.id(), "DISCONNECTED", now) != 1) return false;
			roomDao.insertActivity(UUID.randomUUID(), entry.roomId(), entry.userId(), "DISCONNECTED", now);
			return true;
		}));
	}

	private Instant now() {
		return appTime.now().truncatedTo(ChronoUnit.MICROS);
	}

	private record Connection(RoomDao.EntryRef entry, UUID memberId, String socketId, Instant deadline) {
	}
}
