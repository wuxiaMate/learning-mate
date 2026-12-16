# RoomSnapshotService.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomSnapshotService.java)

스냅숏을 읽을 때 방 현재 버전을 함께 반환한다.

```java
@Service
@RequiredArgsConstructor
public class RoomSnapshotService {
	// ... 의존성과 읽기 전용 트랜잭션 선언 생략
	public RoomSnapshot snapshot(UUID roomId, UUID userId) {
		// ... 멤버십과 집계 조회 생략
		return new RoomSnapshot(summary, room.version(), hostNickname, roomDao.findPinnedNotice(roomId).orElse(null),
				studying, achieved, seats); // 수정
	}
}
```
