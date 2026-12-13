package com.wuxiamate.room.service;

import java.time.temporal.ChronoUnit;
import java.util.UUID;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.room.dao.RoomDao;
import com.wuxiamate.room.dto.request.RoomCreateRequest;
import com.wuxiamate.room.dto.response.RoomSummary;
import com.wuxiamate.user.dao.UserDao;
import com.wuxiamate.user.dto.User;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class RoomService {
	private final RoomDao roomDao;
	private final UserDao userDao;
	private final AppTime appTime;
	private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

	@Transactional
	public RoomSummary create(UUID userId, RoomCreateRequest request) {
		User creator = userDao.findByIdForUpdate(userId)
				.filter(user -> user.getStatus() == User.Status.ACTIVE)
				.orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHENTICATED));
		var prior = roomDao.findCreated(userId, request.requestKey());
		if (prior.isPresent()) {
			return prior.get();
		}

		var now = appTime.now().truncatedTo(ChronoUnit.MICROS);
		UUID roomId = UUID.randomUUID();
		UUID memberId = UUID.randomUUID();
		int capacity = request.capacity() == null ? 12 : request.capacity();
		String passwordHash = request.password() == null ? null : passwordEncoder.encode(request.password());
		roomDao.insertRoom(new RoomDao.Creation(roomId, userId, request.requestKey(), request.name().strip(),
				request.category(), request.goalMinutes(), capacity, passwordHash, nullableText(request.description()),
				nullableText(request.nicknameRule()), now));
		roomDao.insertHostMember(memberId, roomId, userId, creator.getNickname(), now);
		roomDao.insertActivity(UUID.randomUUID(), roomId, userId, "ROOM_CREATED", now);
		String notice = nullableText(request.firstNotice());
		if (notice != null) {
			roomDao.insertNotice(UUID.randomUUID(), roomId, memberId, notice, true, now);
			roomDao.insertActivity(UUID.randomUUID(), roomId, userId, "NOTICE_POSTED", now);
		}
		return roomDao.findCreated(userId, request.requestKey()).orElseThrow();
	}

	private static String nullableText(String value) {
		return value == null || value.isBlank() ? null : value.strip();
	}
}
