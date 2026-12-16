# RoomSnapshotService.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomSnapshotService.java)

현재 방에 접속한 멤버만 상세를 읽고 서비스 시간대의 오늘 범위를 기준으로 자리와 인원 수를 집계한다.

```java
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class RoomSnapshotService {
	// ... 의존성 선언 생략
	@Transactional(readOnly = true)
	public RoomSnapshot snapshot(UUID roomId, UUID userId) {
		// ... 현재 입장과 멤버 여부 검증 생략
		var today = appTime.dayRange(appTime.today());
		var seats = roomDao.listSeats(roomId, userId, today.from(), today.to()); // 추가
		// ... 방장 및 집계 계산 생략
		return new RoomSnapshot(summary, hostNickname, roomDao.findPinnedNotice(roomId).orElse(null),
				studying, achieved, seats);
	}
	// ... 오류 생성 생략
}
```
