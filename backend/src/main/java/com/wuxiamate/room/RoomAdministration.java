package com.wuxiamate.room;

import java.time.temporal.ChronoUnit;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.user.dao.UserDao;
import com.wuxiamate.user.dto.User;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class RoomAdministration {
	private final RoomDao roomDao;
	private final UserDao userDao;
	private final AppTime appTime;

	@Transactional
	public HostTransferResult transferHost(UUID roomId, UUID actorId, HostTransferRequest request) {
		requireHost(roomDao.findRoom(roomId).orElseThrow(RoomAdministration::roomNotFound), actorId);
		UUID targetUserId = roomDao.findTargetUser(roomId, request.memberId())
				.orElseThrow(RoomAdministration::memberNotFound);
		if (actorId.equals(targetUserId)) {
			throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		}

		// Lock the target account before the room, following the same order as account withdrawal.
		userDao.findByIdForUpdate(targetUserId)
				.filter(user -> user.getStatus() == User.Status.ACTIVE)
				.orElseThrow(RoomAdministration::memberNotFound);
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
		return new HostTransferResult(request.memberId(), room.version() + 1);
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

	public record HostTransferRequest(@NotNull UUID memberId, @NotNull @Min(0) Integer version) {
	}

	public record HostTransferResult(UUID memberId, int version) {
	}
}
