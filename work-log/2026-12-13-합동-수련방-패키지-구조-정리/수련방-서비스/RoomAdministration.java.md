# RoomAdministration.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/service/RoomAdministration.java) · [전체 변경 기록](../README.md)

방장 이양, 설정, 퇴장, 탈퇴 시 멤버십 정리를 담당한다. 이양 요청·결과와 탈퇴 이벤트를 분리했다.

이전 위치는 `backend/src/main/java/com/wuxiamate/room/RoomAdministration.java`이다.

```java
// 수정 — 패키지와 참조 경로 반영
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

@Service
@RequiredArgsConstructor
public class RoomAdministration {
	// ... 기존 구현 생략
	private final RoomDao roomDao;
	// ... 기존 구현 생략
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
	// ... 기존 구현 생략
}
```
