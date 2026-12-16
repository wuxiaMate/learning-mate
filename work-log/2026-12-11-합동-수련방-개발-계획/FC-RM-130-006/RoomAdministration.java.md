# RoomAdministration.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomAdministration.java)

현재 방장과 활성 위임 대상, 방 버전을 잠금 안에서 확인하고 위임과 활동 기록을 함께 저장한다.

```java
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class RoomAdministration {
	// ... 의존성 생략
	@Transactional
	public HostTransferResult transferHost(UUID roomId, UUID actorId, HostTransferRequest request) {
		// ... 방장과 대상 계정·멤버 잠금 및 버전 검사 생략
		var now = appTime.now().truncatedTo(ChronoUnit.MICROS);
		roomDao.updateHost(roomId, targetUserId, now); // 추가
		roomDao.insertHostChanged(UUID.randomUUID(), roomId, actorId, request.memberId(), "MANUAL", now);
		return new HostTransferResult(request.memberId(), room.version() + 1);
	}
	// ... 권한 확인과 요청 DTO 생략
}
```
