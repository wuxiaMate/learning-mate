package com.wuxiamate.room;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wuxiamate.global.exception.BusinessException;
import com.wuxiamate.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class RoomActivityService {
	private final RoomDao roomDao;

	@Transactional(readOnly = true)
	public Page recent(UUID roomId, UUID userId, UUID beforeId, int size) {
		if (size < 1 || size > 50) throw new BusinessException(ErrorCode.VALIDATION_FAILED);
		if (roomDao.findMember(roomId, userId).isEmpty()) throw notFound();
		var cursor = beforeId == null ? null : roomDao.activityKey(roomId, beforeId).orElseThrow(RoomActivityService::notFound);
		var rows = roomDao.listActivities(roomId, cursor, size + 1);
		List<Item> items = rows.size() <= size ? rows : rows.subList(0, size);
		return new Page(items, rows.size() > size ? items.getLast().id() : null);
	}

	private static BusinessException notFound() {
		return new BusinessException(ErrorCode.NOT_FOUND);
	}

	public record Item(UUID id, String type, String nickname, Instant occurredAt) {
	}

	public record Page(List<Item> items, UUID nextBeforeId) {
	}

	public record Key(UUID id, Instant occurredAt) {
	}
}
