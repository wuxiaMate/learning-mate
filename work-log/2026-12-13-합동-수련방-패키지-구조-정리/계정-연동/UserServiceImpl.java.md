# UserServiceImpl.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/user/service/UserServiceImpl.java) · [전체 변경 기록](../README.md)

탈퇴 신청 시 방 멤버십 종료를 호출한다. 이동한 관리 서비스의 import를 연결했다.

파일 위치는 그대로 유지했다.

```java
// 수정 — 패키지와 참조 경로 반영
package com.wuxiamate.user.service;

import com.wuxiamate.room.service.RoomAdministration;

/**
 * 사용자 조회와 무호 변경 처리
 * - 조회는 읽기 전용 트랜잭션 사용
 */
@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {
	// ... 기존 구현 생략
	private final RoomAdministration roomAdministration;
	// ... 기존 구현 생략
	private void withdrawLocked(UUID userId) {
		// ... 기존 구현 생략
		roomAdministration.withdrawFromRooms(userId, now);
		// ... 기존 구현 생략
	}
	// ... 기존 구현 생략
}
```
