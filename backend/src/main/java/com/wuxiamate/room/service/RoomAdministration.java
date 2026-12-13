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

/** 방장 위임·설정 변경·퇴장 및 탈퇴 처리 */
@Service
@RequiredArgsConstructor
public class RoomAdministration {
	private final RoomDao roomDao;
	private final UserDao userDao;
	private final AppTime appTime;
	private final ApplicationEventPublisher events;
	private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

	// ------------------------------------------------------------
	// 1. 수동·자동 위임
	// ------------------------------------------------------------

	/**
	 * 1. 본인 위임은 VALIDATION_FAILED, 대상 부재는 ROOM_MEMBER_NOT_FOUND
	 * 2. 사용자 식별자 순으로 계정 잠금 후 방장 권한과 버전 확인, 충돌 시 CONCURRENT_MODIFICATION
	 * 3. 대상 멤버 재확인 후 방장 변경과 위임 이력 저장
	 */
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

	/**
	 * 1. 후보 계정과 방을 잠그고 비활성 및 최근 활동 조건 재검증
	 * 2. 이미 위임했거나 조건 미달이면 false, 성공 시 변경 이력 저장 후 true 반환
	 */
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

	// ------------------------------------------------------------
	// 2. 방 설정 변경
	// ------------------------------------------------------------

	/**
	 * 1. 활성 사용자와 방을 잠그고 방장·버전 검증, 충돌 시 CONCURRENT_MODIFICATION
	 * 2. 기존 인원 미만은 ROOM_CAPACITY_BELOW_MEMBERS, 암호는 유지·교체·제거 중 선택
	 * 3. 설정과 활동 기록 저장 후 방 요약 재조회
	 */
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

	// ------------------------------------------------------------
	// 3. 퇴장과 멤버십 해지
	// ------------------------------------------------------------

	/** 1. 활성 계정 잠금 후 일치하는 참여만 종료, 멤버십 유지 */
	@Transactional
	public void leave(UUID roomId, UUID userId, UUID expectedParticipationId) {
		lockActiveUser(userId);
		var now = appTime.now().truncatedTo(ChronoUnit.MICROS);
		endPresence(roomId, userId, expectedParticipationId, "LEFT", now);
	}

	/**
	 * 1. 방과 멤버 확인 후 이미 탈퇴했거나 요청 멤버가 다르면 종료
	 * 2. 다른 멤버가 남은 방장은 ROOM_HOST_TRANSFER_REQUIRED
	 * 3. 참여와 멤버십 종료 후 마지막 멤버라면 폐쇄 기록 저장
	 */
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

	// ------------------------------------------------------------
	// 4. 회원 탈퇴와 이력 정리
	// ------------------------------------------------------------

	/**
	 * 1. 회원 탈퇴 트랜잭션에서 가입한 방을 차례로 잠그고 참여와 멤버십 종료
	 * 2. 방장이면 후임 승계 또는 방 폐쇄, 계정 잠금 경합 시 대기하지 않고 탈퇴 재시도 유도
	 * 3. 탈퇴 이벤트로 남은 연결 정리 요청
	 */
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

	/** 1. 회원 영구 삭제에 앞서 방 참여와 멤버십 이력 정리 */
	@Transactional(propagation = Propagation.MANDATORY)
	public void purgeAccountHistory(UUID userId) {
		withdrawFromRooms(userId, appTime.now().truncatedTo(ChronoUnit.MICROS));
		roomDao.deleteUserParticipations(userId);
		roomDao.deleteUserMemberships(userId);
	}

	// ------------------------------------------------------------
	// 5. 공통 권한 및 종료 처리
	// ------------------------------------------------------------

	/** 1. 사용자를 잠그고 활성 계정이 아니면 UNAUTHENTICATED */
	private void lockActiveUser(UUID userId) {
		userDao.findByIdForUpdate(userId)
				.filter(user -> user.getStatus() == User.Status.ACTIVE)
				.orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHENTICATED));
	}

	/**
	 * 1. 현재 방과 요청 참여가 일치하지 않으면 무시
	 * 2. 참여 종료가 반영된 경우에만 활동 기록 추가
	 */
	private void endPresence(UUID roomId, UUID userId, UUID expectedParticipationId, String reason, Instant now) {
		roomDao.findActiveParticipation(userId).filter(active -> roomId.equals(active.roomId()))
				.filter(active -> expectedParticipationId == null || expectedParticipationId.equals(active.id()))
				.ifPresent(active -> {
					if (roomDao.endParticipation(active.id(), reason, now) == 1) {
						roomDao.insertActivity(UUID.randomUUID(), roomId, userId, "LEFT", now);
					}
				});
	}

	/**
	 * 1. 폐쇄 상태면 ROOM_CLOSED, 방장이 아니면 ROOM_HOST_REQUIRED
	 * 2. 검증한 방 정보 반환
	 */
	static RoomDao.RoomRow requireHost(RoomDao.RoomRow room, UUID actorId) {
		if (!"OPEN".equals(room.status())) {
			throw new BusinessException(ErrorCode.ROOM_CLOSED);
		}
		if (!actorId.equals(room.hostId())) {
			throw new BusinessException(ErrorCode.ROOM_HOST_REQUIRED);
		}
		return room;
	}

	/** 1. 방 조회 실패에 사용할 NOT_FOUND 예외 생성 */
	private static BusinessException roomNotFound() {
		return new BusinessException(ErrorCode.NOT_FOUND);
	}

	/** 1. 대상 멤버 조회 실패에 사용할 ROOM_MEMBER_NOT_FOUND 예외 생성 */
	private static BusinessException memberNotFound() {
		return new BusinessException(ErrorCode.ROOM_MEMBER_NOT_FOUND);
	}
}
