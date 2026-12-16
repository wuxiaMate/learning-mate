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

/** 멤버십 확인과 입장·좌석 변경 처리 */
@Service
@RequiredArgsConstructor
public class RoomAdmission {
	private static final Pattern PROHIBITED_NICKNAME = Pattern.compile(
			"(?i)(https?://|www\\.|@|[0-9][0-9 -]{7,}[0-9]|씨발|시발|병신|개새끼|광고문의|대출문의)");
	private static final int PASSWORD_ATTEMPT_LIMIT = 5;
	private static final long PASSWORD_WINDOW_SECONDS = 60;

	private final RoomDao roomDao;
	private final UserDao userDao;
	private final AppTime appTime;
	private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
	private final ConcurrentMap<PasswordKey, Attempts> passwordAttempts = new ConcurrentHashMap<>();

	// ------------------------------------------------------------
	// 1. 입장 정보와 참여 처리
	// ------------------------------------------------------------

	/** 1. 열린 방과 회원의 기존 멤버십으로 입장 전 상태 구성, 방 부재 시 NOT_FOUND */
	@Transactional(readOnly = true)
	public RoomEntry entry(UUID roomId, UUID userId) {
		var room = open(roomDao.findRoom(roomId).orElseThrow(RoomAdmission::notFound));
		return entry(room, userId);
	}

	/**
	 * 1. 사용자와 방을 잠그고 동일 입장은 복원, 다른 방이면 ROOM_ALREADY_PRESENT
	 * 2. 신규 멤버는 정원과 암호 검사, 초과 시 ROOM_FULL
	 * 3. 영상 동의 및 별명 확인 후 멤버십 저장 또는 갱신
	 * 4. 새 참여와 활동 저장 후 입장 정보 반환
	 */
	@Transactional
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

	// ------------------------------------------------------------
	// 2. 좌석 설정과 멤버 갱신
	// ------------------------------------------------------------

	/**
	 * 1. 사용자·방과 멤버십 확인 후 버전 불일치 시 CONCURRENT_MODIFICATION
	 * 2. 별명과 영상 동의 확인 후 좌석 및 현 참여 동의 시각 갱신
	 */
	@Transactional
	public RoomEntry.Participation updateSeat(UUID roomId, UUID userId, RoomSeatUpdateRequest request) {
		userDao.findByIdForUpdate(userId).filter(user -> user.getStatus() == User.Status.ACTIVE)
				.orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHENTICATED));
		var room = open(roomDao.lockRoom(roomId).orElseThrow(RoomAdmission::notFound));
		var participation = roomDao.findActiveParticipation(userId)
				.filter(active -> roomId.equals(active.roomId()) && request.participationId().equals(active.id()))
				.orElseThrow(RoomAdmission::notFound);
		var member = roomDao.findMember(roomId, userId).orElseThrow(RoomAdmission::notFound);
		if (request.version() != member.version()) throw new BusinessException(ErrorCode.CONCURRENT_MODIFICATION);
		var now = appTime.now().truncatedTo(ChronoUnit.MICROS);
		var choice = request.seatChoice();
		Instant consentedAt = choice.consentedAt(now);
		writeSeat(member, nickname(request.nickname(), member.nickname()), request.statusMessage(), choice, now);
		roomDao.updateParticipationConsent(participation.id(), consentedAt);
		return new RoomEntry.Participation(participation.id(), entry(room, userId), choice.displayMode());
	}

	// ------------------------------------------------------------
	// 3. 입장 상태 구성과 멤버 정보 검증
	// ------------------------------------------------------------

	/** 1. 조회된 방의 요약·멤버십·암호 필요 여부 조합, 요약 누락 시 NOT_FOUND */
	private RoomEntry entry(RoomDao.RoomRow room, UUID userId) {
		var member = roomDao.findMember(room.id(), userId).orElse(null);
		boolean owned = userId.equals(room.hostId());
		var summary = roomDao.findSummary(room.id(), userId).orElseThrow(RoomAdmission::notFound);
		return new RoomEntry(summary, room.nicknameRule(), owned, member == null && room.passwordHash() != null, member);
	}

	/** 1. 닫힌 방은 ROOM_CLOSED, 열린 방은 입력 행 반환 */
	private RoomDao.RoomRow open(RoomDao.RoomRow room) {
		if (!"OPEN".equals(room.status())) {
			throw new BusinessException(ErrorCode.ROOM_CLOSED);
		}
		return room;
	}

	/** 1. 신규 멤버와 좌석 저장, 별명 중복 시 ROOM_NICKNAME_TAKEN */
	private void saveMember(UUID roomId, UUID userId, UUID memberId, String nickname, RoomJoinRequest request,
			RoomSeatChoice choice, Instant now) {
		try {
			roomDao.insertMember(new RoomDao.NewMember(memberId, roomId, userId, nickname, trimStatus(request.statusMessage()),
					choice.displayMode(), choice.petLook(), now));
		} catch (DuplicateKeyException exception) {
			throw new BusinessException(ErrorCode.ROOM_NICKNAME_TAKEN);
		}
	}

	/** 1. 별명·상태·좌석 설정 갱신, 중복 별명은 ROOM_NICKNAME_TAKEN */
	private void writeSeat(RoomEntry.Member member, String nickname, String statusMessage, RoomSeatChoice choice,
			Instant now) {
		try {
			roomDao.updateMemberSeat(member.id(), nickname, trimStatus(statusMessage), choice.displayMode(), choice.petLook(), now);
		} catch (DuplicateKeyException exception) {
			throw new BusinessException(ErrorCode.ROOM_NICKNAME_TAKEN);
		}
	}

	/** 1. 상태 메시지의 앞뒤 공백 정리 */
	private static String trimStatus(String statusMessage) {
		return statusMessage == null ? null : statusMessage.strip();
	}

	/** 1. 요청 별명 또는 기본값 선택 후 금지 표현 검사, 위반 시 ROOM_NICKNAME_INVALID */
	private static String nickname(String requested, String fallback) {
		String value = requested == null ? fallback : requested.strip();
		int length = value.codePointCount(0, value.length());
		if (length < 2 || length > 12 || PROHIBITED_NICKNAME.matcher(value).find()) {
			throw new BusinessException(ErrorCode.ROOM_NICKNAME_INVALID);
		}
		return value;
	}

	// ------------------------------------------------------------
	// 4. 암호 시도 제한
	// ------------------------------------------------------------

	/**
	 * 1. 비밀번호가 없는 방은 검사 생략, 실패 제한 중이면 ROOM_PASSWORD_LIMIT
	 * 2. 불일치 시 시도 횟수 기록 후 ROOM_PASSWORD_MISMATCH, 성공 시 실패 이력 해제
	 */
	private void checkPassword(RoomDao.RoomRow room, UUID userId, String password, Instant now) {
		if (room.passwordHash() == null) {
			return;
		}
		var key = new PasswordKey(room.id(), userId);
		passwordAttempts.entrySet().removeIf(entry -> !now.isBefore(entry.getValue().expiresAt()));
		var attempts = passwordAttempts.get(key);
		if (attempts != null && attempts.count() >= PASSWORD_ATTEMPT_LIMIT) {
			throw new BusinessException(ErrorCode.ROOM_PASSWORD_LIMIT);
		}
		if (password == null || !passwordEncoder.matches(password, room.passwordHash())) {
			int count = attempts == null ? 1 : attempts.count() + 1;
			passwordAttempts.put(key, new Attempts(count, now.plusSeconds(PASSWORD_WINDOW_SECONDS)));
			throw new BusinessException(ErrorCode.ROOM_PASSWORD_MISMATCH);
		}
		passwordAttempts.remove(key);
	}

	/** 1. 요청 리소스가 없거나 열람할 수 없을 때 사용할 NOT_FOUND 예외 생성 */
	private static BusinessException notFound() {
		return new BusinessException(ErrorCode.NOT_FOUND);
	}

	/** 방과 사용자별 암호 실패 집계 키 */
	private record PasswordKey(UUID roomId, UUID userId) {
	}

	/** 암호 오류 횟수와 제한 만료 시각 */
	private record Attempts(int count, Instant expiresAt) {
	}
}
