# RoomActivityService.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/service/RoomActivityService.java) · [전체 변경 기록](../README.md)

멤버의 활동 조회 권한과 페이지 크기를 검사한다. 페이지 응답은 DTO가 맡고 커서 조회 타입은 DAO가 맡는다.

이전 위치는 `backend/src/main/java/com/wuxiamate/room/RoomActivityService.java`이다.

```java
// 수정 — 패키지와 참조 경로 반영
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
```

## 선언부 주석 보완

선언 앞에서 역할과 처리 순서를 확인할 수 있도록 정리했다. 실행 로직은 유지했다.

```java
// 추가 · 선언부에서 처리 순서와 적용 조건 안내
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
// … 기존 구현 생략
```
