# RoomService.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomService.java)

사용자 잠금으로 같은 계정의 요청을 직렬화하고 재요청이면 기존 방을 반환한다. 방과 방장 멤버, 고정 공지, 생성 로그는 같은 트랜잭션에서 저장한다.

```java
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class RoomService {
	// ... 의존성 생략
	@Transactional
	public RoomSummary create(UUID userId, RoomCreateRequest request) {
		// ... 사용자 잠금 생략
		var prior = roomDao.findCreated(userId, request.requestKey()); // 추가
		if (prior.isPresent()) {
			return prior.get();
		}
		// ... 방 생성, 비밀번호 해시, 방장과 첫 공지 저장 생략
		roomDao.insertActivity(UUID.randomUUID(), roomId, userId, "ROOM_CREATED", now);
		return roomDao.findCreated(userId, request.requestKey()).orElseThrow();
	}
	// ... 기존 구현 생략
}
```
