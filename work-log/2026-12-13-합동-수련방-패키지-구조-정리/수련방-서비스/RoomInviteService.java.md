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
