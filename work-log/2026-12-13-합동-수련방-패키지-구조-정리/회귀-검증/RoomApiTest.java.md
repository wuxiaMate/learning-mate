# RoomApiTest.java

[원본 파일](../../../backend/src/test/java/com/wuxiamate/room/RoomApiTest.java) · [전체 변경 기록](../README.md)

수련방 HTTP, 영상 신호, 예약 작업, 탈퇴 회귀 테스트다. 스케줄러와 웹소켓 핸들러의 새 경로를 사용한다.

파일 위치는 그대로 유지했다.

```java
// 수정 — 패키지와 참조 경로 반영
package com.wuxiamate.room;

import com.wuxiamate.room.scheduler.RoomActivityCleanupJob;
import com.wuxiamate.room.scheduler.RoomInactiveHostJob;
import com.wuxiamate.room.websocket.RoomSignalHandler;

class RoomApiTest extends FocusDataApiTestSupport {
	// ... 기존 구현 생략
	@Autowired
	private RoomSignalHandler roomSignals;
	@Autowired
	private RoomActivityCleanupJob roomActivityCleanup;
	@Autowired
	private RoomInactiveHostJob roomInactiveHostJob;
	// ... 기존 구현 생략
	void roomSocketReconnectRetainsMembershipAndExpiresOnlyTheEntry() throws Exception {
		// ... 기존 구현 생략
			roomSignals.checkActiveSockets();
		// ... 기존 구현 생략
	}
	// ... 기존 구현 생략
}
```
