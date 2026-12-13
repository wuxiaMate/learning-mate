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

## 선언부 주석 보완

선언 앞에서 역할과 처리 순서를 확인할 수 있도록 정리했다. 실행 로직은 유지했다.

```java
// 추가 · 선언부에서 처리 순서와 적용 조건 안내
/** 방장 위임·설정 변경·퇴장 및 탈퇴 처리 */
@Service
@RequiredArgsConstructor
public class RoomAdministration {
	private final RoomDao roomDao;
	private final UserDao userDao;
	private final AppTime appTime;
	private final ApplicationEventPublisher events;
	private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

	// ------------------------------------------------------------
	// 1. 수동·자동 위임
	// ------------------------------------------------------------

	/**
	 * 1. 본인 위임은 VALIDATION_FAILED, 대상 부재는 ROOM_MEMBER_NOT_FOUND
	 * 2. 사용자 식별자 순으로 계정 잠금 후 방장 권한과 버전 확인, 충돌 시 CONCURRENT_MODIFICATION
	 * 3. 대상 멤버 재확인 후 방장 변경과 위임 이력 저장
	 */
	@Transactional
// … 기존 구현 생략
```
