package com.wuxiamate.room.service;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;
import com.wuxiamate.room.dao.RoomDao;
import com.wuxiamate.room.dto.response.RoomActivityPage;

import lombok.RequiredArgsConstructor;

/** 멤버 전용 활동 내역 조회 */
@Service
@RequiredArgsConstructor
public class RoomActivityService {
	private final RoomDao roomDao;

	// ------------------------------------------------------------
	// 1. 활동 내역 조회
	// ------------------------------------------------------------

	/**
	 * 1. 크기가 1~50 밖이면 VALIDATION_FAILED, 멤버 또는 커서가 없으면 NOT_FOUND
	 * 2. 한 건을 더 읽어 다음 페이지 존재 여부와 마지막 기준점 반환
	 */
	@Transactional(readOnly = true)
	public RoomActivityPage recent(UUID roomId, UUID userId, UUID beforeId, int size) {
		if (size < 1 || size > 50) throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		if (roomDao.findMember(roomId, userId).isEmpty()) throw notFound();
		var cursor = beforeId == null ? null : roomDao.activityKey(roomId, beforeId).orElseThrow(RoomActivityService::notFound);
		var rows = roomDao.listActivities(roomId, cursor, size + 1);
		List<RoomActivityPage.Item> items = rows.size() <= size ? rows : rows.subList(0, size);
		return new RoomActivityPage(items, rows.size() > size ? items.getLast().id() : null);
	}

	/** 1. 요청 리소스가 없거나 열람할 수 없을 때 사용할 NOT_FOUND 예외 생성 */
	private static BusinessException notFound() {
		return new BusinessException(ErrorCode.NOT_FOUND);
	}
}
