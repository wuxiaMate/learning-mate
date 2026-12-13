package com.wuxiamate.room.service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.room.dao.RoomDao;
import com.wuxiamate.room.dto.request.RoomHostTransferRequest;
import com.wuxiamate.room.dto.request.RoomSettingsRequest;
import com.wuxiamate.room.dto.response.RoomHostTransferResult;
import com.wuxiamate.room.dto.response.RoomSummary;
import com.wuxiamate.room.event.MembershipsWithdrawn;
import com.wuxiamate.user.dao.UserDao;
import com.wuxiamate.user.dto.User;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class RoomAdministration {
	private final RoomDao roomDao;
	private final UserDao userDao;
	private final AppTime appTime;
	private final ApplicationEventPublisher events;
	private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

	@Transactional
	public RoomHostTransferResult transferHost(UUID roomId, UUID actorId, RoomHostTransferRequest request) {
		requireHost(roomDao.findRoom(roomId).orElseThrow(RoomAdministration::roomNotFound), actorId);
		UUID targetUserId = roomDao.findTargetUser(roomId, request.memberId())
				.orElseThrow(RoomAdministration::memberNotFound);
		if (actorId.equals(targetUserId)) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		}

		for (UUID accountId : List.of(actorId, targetUserId).stream().sorted().toList()) {
			userDao.findByIdForUpdate(accountId).filter(user -> user.getStatus() == User.Status.ACTIVE)
					.orElseThrow(() -> accountId.equals(actorId)
							? new BusinessException(ErrorCode.UNAUTHENTICATED) : memberNotFound());
		}
		var room = requireHost(roomDao.lockRoom(roomId).orElseThrow(RoomAdministration::roomNotFound), actorId);
		if (room.version() != request.version()) {
			throw new BusinessException(ErrorCode.CONCURRENT_MODIFICATION);
		}
		if (roomDao.lockTargetUser(roomId, request.memberId()).filter(targetUserId::equals).isEmpty()) {
			throw memberNotFound();
		}
		var now = appTime.now().truncatedTo(ChronoUnit.MICROS);
		roomDao.updateHost(roomId, targetUserId, now);
		roomDao.insertHostChanged(UUID.randomUUID(), roomId, actorId, request.memberId(), "MANUAL", now);
		return new RoomHostTransferResult(request.memberId(), room.version() + 1);
	}

	@Transactional
	public boolean delegateInactiveHost(UUID roomId, UUID candidateId, Instant cutoff) {
		if (userDao.findByIdForUpdate(candidateId).filter(user -> user.getStatus() == User.Status.ACTIVE).isEmpty()) {
			return false;
		}
		var room = roomDao.lockRoom(roomId).orElse(null);
		if (room == null || candidateId.equals(room.hostId()) || !roomDao.isHostInactive(roomId, cutoff)) {
			return false;
		}
		var memberId = roomDao.findRecentMember(roomId, candidateId, cutoff).orElse(null);
		if (memberId == null) {
			return false;
		}

		var now = appTime.now().truncatedTo(ChronoUnit.MICROS);
		roomDao.updateHost(roomId, candidateId, now);
		roomDao.insertHostChanged(UUID.randomUUID(), roomId, null, memberId, "INACTIVE", now);
		return true;
	}

	@Transactional
	public RoomSummary updateSettings(UUID roomId, UUID actorId, RoomSettingsRequest request) {
		lockActiveUser(actorId);
		var room = requireHost(roomDao.lockRoom(roomId).orElseThrow(RoomAdministration::roomNotFound), actorId);
		if (room.version() != request.version()) {
			throw new BusinessException(ErrorCode.CONCURRENT_MODIFICATION);
		}
		if (request.capacity() < roomDao.countMembers(roomId)) {
			throw new BusinessException(ErrorCode.ROOM_CAPACITY_BELOW_MEMBERS);
		}
		String passwordHash = switch (request.passwordAction()) {
			case KEEP -> room.passwordHash();
			case SET -> passwordEncoder.encode(request.password());
			case REMOVE -> null;
		};
		var now = appTime.now().truncatedTo(ChronoUnit.MICROS);
		roomDao.updateSettings(new RoomDao.SettingsUpdate(roomId, request.name(), request.category(), request.goalMinutes(),
				request.capacity(), request.description(), request.nicknameRule(), passwordHash, now));
		roomDao.insertActivity(UUID.randomUUID(), roomId, actorId, "ROOM_UPDATED", now);
		return roomDao.findSummary(roomId, actorId).orElseThrow(RoomAdministration::roomNotFound);
	}

	@Transactional
	public void leave(UUID roomId, UUID userId, UUID expectedParticipationId) {
		lockActiveUser(userId);
		var now = appTime.now().truncatedTo(ChronoUnit.MICROS);
		endPresence(roomId, userId, expectedParticipationId, "LEFT", now);
	}

	@Transactional
	public void quit(UUID roomId, UUID userId, UUID expectedMemberId) {
		lockActiveUser(userId);
		var room = roomDao.lockRoom(roomId).orElseThrow(RoomAdministration::roomNotFound);
		var member = roomDao.findMember(roomId, userId).orElse(null);
		if (member == null || (expectedMemberId != null && !expectedMemberId.equals(member.id()))) {
			return;
		}
		boolean last = roomDao.countMembers(roomId) == 1;
		if (userId.equals(room.hostId()) && !last) {
			throw new BusinessException(ErrorCode.ROOM_HOST_TRANSFER_REQUIRED);
		}
		var now = appTime.now().truncatedTo(ChronoUnit.MICROS);
		endPresence(roomId, userId, null, "QUIT", now);
		roomDao.endMember(member.id(), "QUIT", now);
		roomDao.insertActivity(UUID.randomUUID(), roomId, userId, "MEMBER_QUIT", now);
		if (last) {
			roomDao.closeRoom(roomId, now);
			roomDao.insertActivity(UUID.randomUUID(), roomId, userId, "ROOM_CLOSED", now);
		}
	}

	@Transactional(propagation = Propagation.MANDATORY)
	public void withdrawFromRooms(UUID userId, Instant now) {
		List<UUID> roomIds = roomDao.findActiveRoomIds(userId);
		for (UUID roomId : roomIds) {
			var room = roomDao.lockRoom(roomId).orElseThrow(RoomAdministration::roomNotFound);
			var member = roomDao.findMember(roomId, userId).orElseThrow(RoomAdministration::memberNotFound);
			endPresence(roomId, userId, null, "WITHDRAWN", now);
			roomDao.endMember(member.id(), "WITHDRAWN", now);
			roomDao.insertActivity(UUID.randomUUID(), roomId, userId, "MEMBER_QUIT", now);
			if ("OPEN".equals(room.status()) && userId.equals(room.hostId())) {
				var successor = roomDao.pickWithdrawalSuccessor(roomId).orElse(null);
				if (successor == null) {
					roomDao.closeRoom(roomId, now);
					roomDao.insertActivity(UUID.randomUUID(), roomId, userId, "ROOM_CLOSED", now);
				} else {
					// Other room writers lock the account before the room. Retry the withdrawal if it is busy.
					userDao.findByIdForUpdateNowait(successor.userId())
							.filter(user -> user.getStatus() == User.Status.ACTIVE)
							.orElseThrow(RoomAdministration::memberNotFound);
					roomDao.updateHost(roomId, successor.userId(), now);
					roomDao.insertHostChanged(UUID.randomUUID(), roomId, userId, successor.id(), "WITHDRAWN", now);
				}
			}
		}
		if (!roomIds.isEmpty()) events.publishEvent(new MembershipsWithdrawn(userId, roomIds));
	}

	@Transactional(propagation = Propagation.MANDATORY)
	public void purgeAccountHistory(UUID userId) {
		withdrawFromRooms(userId, appTime.now().truncatedTo(ChronoUnit.MICROS));
		roomDao.deleteUserParticipations(userId);
		roomDao.deleteUserMemberships(userId);
	}

	private void lockActiveUser(UUID userId) {
		userDao.findByIdForUpdate(userId)
				.filter(user -> user.getStatus() == User.Status.ACTIVE)
				.orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHENTICATED));
	}

	private void endPresence(UUID roomId, UUID userId, UUID expectedParticipationId, String reason, Instant now) {
		roomDao.findActiveParticipation(userId).filter(active -> roomId.equals(active.roomId()))
				.filter(active -> expectedParticipationId == null || expectedParticipationId.equals(active.id()))
				.ifPresent(active -> {
					if (roomDao.endParticipation(active.id(), reason, now) == 1) {
						roomDao.insertActivity(UUID.randomUUID(), roomId, userId, "LEFT", now);
					}
				});
	}

	static RoomDao.RoomRow requireHost(RoomDao.RoomRow room, UUID actorId) {
		if (!"OPEN".equals(room.status())) {
			throw new BusinessException(ErrorCode.ROOM_CLOSED);
		}
		if (!actorId.equals(room.hostId())) {
			throw new BusinessException(ErrorCode.ROOM_HOST_REQUIRED);
		}
		return room;
	}

	private static BusinessException roomNotFound() {
		return new BusinessException(ErrorCode.NOT_FOUND);
	}

	private static BusinessException memberNotFound() {
		return new BusinessException(ErrorCode.ROOM_MEMBER_NOT_FOUND);
	}
}
