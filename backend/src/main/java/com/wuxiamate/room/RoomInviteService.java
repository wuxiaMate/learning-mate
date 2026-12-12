package com.wuxiamate.room;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.time.AppTime;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class RoomInviteService {
	private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
	private final SecureRandom secureRandom = new SecureRandom();
	private final RoomDao roomDao;
	private final AppTime appTime;

	/** 1. 멤버 여부 확인 후 유효한 초대만 조회 */
	@Transactional(readOnly = true)
	public Invite current(UUID roomId, UUID userId) {
		roomDao.findMember(roomId, userId).orElseThrow(RoomInviteService::missing);
		return roomDao.findInvite(roomId, appTime.now()).orElse(null);
	}

	/**
	 * 1. 열린 방을 잠그고 방장 권한 확인
	 * 2. 기존 코드를 새 난수로 교체하고 24시간 뒤 만료
	 */
	@Transactional
	public Invite issue(UUID roomId, UUID userId) {
		var room = roomDao.lockRoom(roomId).filter(row -> "OPEN".equals(row.status()))
				.orElseThrow(RoomInviteService::missing);
		RoomAdministration.requireHost(room, userId);
		var code = new StringBuilder(12);
		for (int i = 0; i < 12; i++) code.append(ALPHABET.charAt(secureRandom.nextInt(ALPHABET.length())));
		var expiresAt = appTime.now().truncatedTo(ChronoUnit.MICROS).plus(1, ChronoUnit.DAYS);
		roomDao.saveInvite(roomId, code.toString(), expiresAt);
		return new Invite(code.toString(), expiresAt);
	}

	private static BusinessException missing() {
		return new BusinessException(ErrorCode.NOT_FOUND);
	}

	public record Invite(String code, Instant expiresAt) {
	}
}
