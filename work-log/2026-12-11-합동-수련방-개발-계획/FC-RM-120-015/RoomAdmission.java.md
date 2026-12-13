# RoomAdmission.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomAdmission.java)

사용자·방 잠금에서 정원과 비밀번호를 검사하고, 멤버십과 입장을 같이 저장한다. 동의 시각은 각 입장 행에 둔다.

```java
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class RoomAdmission {
	// ... 의존성과 조회 생략
	@Transactional
	public RoomEntry.Participation join(UUID roomId, UUID userId, RoomJoinRequest request) {
		// ... 사용자·방 잠금, 재시도, 비밀번호·자리 검사 생략
		UUID participationId = UUID.randomUUID();
		roomDao.insertParticipation(participationId, roomId, userId, memberId, consentedAt, now); // 추가
		roomDao.insertActivity(UUID.randomUUID(), roomId, userId, "JOINED", now);
		return new RoomEntry.Participation(participationId, entry(room, userId), choice.displayMode());
	}
	// ... 닉네임·비밀번호 검증 생략
}
```
