package com.wuxiamate.room.service;

import java.security.SecureRandom;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.room.dao.RoomDao;
import com.wuxiamate.room.dto.response.RoomInvite;
import com.wuxiamate.room.dto.response.RoomSummary;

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
	public RoomInvite current(UUID roomId, UUID userId) {
		roomDao.findMember(roomId, userId).orElseThrow(RoomInviteService::missing);
		return roomDao.findInvite(roomId, appTime.now()).orElse(null);
	}

	/**
	 * 1. 열린 방을 잠그고 방장 권한 확인
	 * 2. 기존 코드를 새 난수로 교체하고 24시간 뒤 만료
	 */
	@Transactional
	public RoomInvite issue(UUID roomId, UUID userId) {
		var room = roomDao.lockRoom(roomId).filter(row -> "OPEN".equals(row.status()))
				.orElseThrow(RoomInviteService::missing);
		RoomAdministration.requireHost(room, userId);
		var code = new StringBuilder(12);
		for (int i = 0; i < 12; i++) code.append(ALPHABET.charAt(secureRandom.nextInt(ALPHABET.length())));
		var expiresAt = appTime.now().truncatedTo(ChronoUnit.MICROS).plus(1, ChronoUnit.DAYS);
		roomDao.saveInvite(roomId, code.toString(), expiresAt);
		return new RoomInvite(code.toString(), expiresAt);
	}

	/** 1. 코드 정규화 및 유효 기간 확인 후 공개 목록과 같은 방 요약만 반환 */
	@Transactional(readOnly = true)
	public RoomSummary resolve(String input, UUID userId) {
		String code = input.strip().replace("-", "").toUpperCase(Locale.ROOT);
		if (!code.matches("[A-Z2-9]{12}")) throw missing();
		return roomDao.resolveInvite(userId, code, appTime.now()).orElseThrow(RoomInviteService::missing);
	}

	private static BusinessException missing() {
		return new BusinessException(ErrorCode.NOT_FOUND);
	}
}
