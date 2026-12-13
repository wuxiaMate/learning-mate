# RoomInviteService.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/service/RoomInviteService.java) · [전체 변경 기록](../README.md)

방장 권한 확인 후 초대 코드를 발급하고 유효한 코드로 방을 조회한다. 초대 응답을 서비스 외부로 옮겼다.

이전 위치는 `backend/src/main/java/com/wuxiamate/room/RoomInviteService.java`이다.

```java
// 수정 — 패키지와 참조 경로 반영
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
	// ... 기존 구현 생략
	private final RoomDao roomDao;
	// ... 기존 구현 생략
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
	// ... 기존 구현 생략
}
```

## 선언부 주석 보완

선언 앞에서 역할과 처리 순서를 확인할 수 있도록 정리했다. 실행 로직은 유지했다.

```java
// 추가 · 선언부에서 처리 순서와 적용 조건 안내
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
// … 기존 구현 생략
```
