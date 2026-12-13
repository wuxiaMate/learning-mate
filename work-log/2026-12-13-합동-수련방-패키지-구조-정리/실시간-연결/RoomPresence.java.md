# RoomPresence.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/websocket/RoomPresence.java) · [전체 변경 기록](../README.md)

참여별 연결과 재접속 유예를 관리한다. 입장 전 만료 처리와 연결 끊김 목록만 외부 호출을 허용했다.

이전 위치는 `backend/src/main/java/com/wuxiamate/room/RoomPresence.java`이다.

```java
// 수정 — 패키지와 참조 경로 반영
package com.wuxiamate.room.websocket;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import com.wuxiamate.global.time.AppTime;
import com.wuxiamate.room.dao.RoomDao;
import com.wuxiamate.user.dao.UserDao;

@Component
public class RoomPresence {
	// ... 기존 구현 생략
	private final RoomDao roomDao;
	// ... 기존 구현 생략
	public List<UUID> disconnecting(UUID roomId) {
		return connections.values().stream()
				.filter(connection -> connection.deadline() != null && connection.entry().roomId().equals(roomId))
				.map(Connection::memberId).toList();
	}
	// ... 기존 구현 생략
	public synchronized void expireBeforeJoining(UUID roomId, UUID userId) {
		roomDao.findActiveParticipation(userId).filter(entry -> roomId.equals(entry.roomId()))
				.map(entry -> connections.get(entry.id())).filter(connection -> connection.deadline() != null)
				.ifPresent(connection -> {
					Instant now = now();
					if (!now.isBefore(connection.deadline())) {
						expire(connection.entry(), now);
						connections.remove(connection.entry().id());
					}
				});
	}
	// ... 기존 구현 생략
}
```

## 선언부 주석 보완

선언 앞에서 역할과 처리 순서를 확인할 수 있도록 정리했다. 실행 로직은 유지했다.

```java
// 추가 · 선언부에서 처리 순서와 적용 조건 안내
/** 소켓 재접속 유예 시간과 참여 종료 관리 */
@Component
public class RoomPresence {
	private static final long GRACE_SECONDS = 120;

	private final RoomDao roomDao;
	private final UserDao userDao;
	private final AppTime appTime;
	private final TransactionTemplate transaction;
	private final Instant recoveryGraceUntil;
	private final Map<UUID, Connection> connections = new ConcurrentHashMap<>();

	/** 1. 영속 참여 기록 복구를 위해 시작 직후 120초의 재연결 유예 설정 */
	public RoomPresence(RoomDao roomDao, UserDao userDao, AppTime appTime, TransactionTemplate transaction) {
// … 기존 구현 생략
```
