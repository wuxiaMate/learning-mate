# RoomAdministration.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomAdministration.java)

문파로 나가기는 현재 접속만 닫고, 방 그만두기는 멤버를 탈퇴시킨다. 마지막 멤버면 방을 닫는다.

```java
@Service
@RequiredArgsConstructor
public class RoomAdministration {
	// ... 기존 의존성 생략
	@Transactional
	public void leave(UUID roomId, UUID userId, UUID expectedParticipationId) {
		lockActiveUser(userId);
		var now = appTime.now().truncatedTo(ChronoUnit.MICROS);
		endPresence(roomId, userId, expectedParticipationId, "LEFT", now); // 추가
	}
	// ... 멤버 탈퇴와 방 닫기 생략
}
```
