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

@Service
@RequiredArgsConstructor
public class RoomActivityService {
	private final RoomDao roomDao;

	@Transactional(readOnly = true)
	public RoomActivityPage recent(UUID roomId, UUID userId, UUID beforeId, int size) {
		if (size < 1 || size > 50) throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		if (roomDao.findMember(roomId, userId).isEmpty()) throw notFound();
		var cursor = beforeId == null ? null : roomDao.activityKey(roomId, beforeId).orElseThrow(RoomActivityService::notFound);
		var rows = roomDao.listActivities(roomId, cursor, size + 1);
		List<RoomActivityPage.Item> items = rows.size() <= size ? rows : rows.subList(0, size);
		return new RoomActivityPage(items, rows.size() > size ? items.getLast().id() : null);
	}

	private static BusinessException notFound() {
		return new BusinessException(ErrorCode.NOT_FOUND);
	}
}
