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

## 선언부 주석 보완

선언 앞에서 역할과 처리 순서를 확인할 수 있도록 정리했다. 실행 로직은 유지했다.

```java
// 추가 · 선언부에서 처리 순서와 적용 조건 안내
/** 실제 로그인과 소켓을 포함한 방 운영 통합 검증 */
class RoomApiTest extends FocusDataApiTestSupport {
	@LocalServerPort
	private int port;
	@Autowired
	private RoomSignalHandler roomSignals;
	@Autowired
	private RoomActivityCleanupJob roomActivityCleanup;
	@Autowired
	private RoomInactiveHostJob roomInactiveHostJob;
	@Autowired
	private AccountPurgeService accountPurgeService;

	// ------------------------------------------------------------
	// 1. 초대와 공지
	// ------------------------------------------------------------

	/** 1. 초대 만료와 코드 검색 후에도 입장 조건 유지 검증 */
	@Test
// … 기존 구현 생략
```
