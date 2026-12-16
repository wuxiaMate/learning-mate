# RoomDao.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomDao.java)

현재 입장, 활성 멤버, 열린 방의 종료를 각각 처리한다.

```java
import java.time.Instant;

public interface RoomDao {
	// ... 기존 기능 생략
	int endParticipation(@Param("id") UUID id, @Param("reason") String reason, @Param("now") Instant now);
	void endMember(@Param("id") UUID id, @Param("reason") String reason, @Param("now") Instant now);
	void closeRoom(@Param("roomId") UUID roomId, @Param("now") Instant now); // 추가
}
```
