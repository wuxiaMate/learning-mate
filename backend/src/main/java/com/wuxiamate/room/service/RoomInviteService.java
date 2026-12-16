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

/** 방 초대 코드 발급과 유효성 확인 */
@Service
@RequiredArgsConstructor
public class RoomInviteService {
	private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
	private final SecureRandom secureRandom = new SecureRandom();
	private final RoomDao roomDao;
	private final AppTime appTime;

	// ------------------------------------------------------------
	// 1. 초대 관리
	// ------------------------------------------------------------

	/** 1. 비멤버는 NOT_FOUND, 유효한 초대가 없으면 빈 결과 반환 */
	@Transactional(readOnly = true)
	public RoomInvite current(UUID roomId, UUID userId) {
		roomDao.findMember(roomId, userId).orElseThrow(RoomInviteService::missing);
		return roomDao.findInvite(roomId, appTime.now()).orElse(null);
	}

	/**
	 * 1. 열린 방 잠금 후 방장 권한 검사, 없으면 NOT_FOUND 또는 ROOM_HOST_REQUIRED
	 * 2. 12자리 난수 코드와 24시간 뒤 만료 시각으로 기존 초대 교체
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

	/**
	 * 1. 공백과 구분자 정리 후 12자리 형식과 유효 기간 검사, 실패 시 NOT_FOUND
	 * 2. 공개 가능한 방 요약 반환
	 */
	@Transactional(readOnly = true)
	public RoomSummary resolve(String input, UUID userId) {
		String code = input.strip().replace("-", "").toUpperCase(Locale.ROOT);
		if (!code.matches("[A-Z2-9]{12}")) throw missing();
		return roomDao.resolveInvite(userId, code, appTime.now()).orElseThrow(RoomInviteService::missing);
	}

	/** 1. 유효한 초대를 찾지 못한 경우 사용할 NOT_FOUND 예외 생성 */
	private static BusinessException missing() {
		return new BusinessException(ErrorCode.NOT_FOUND);
	}
}
