# RoomDao.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomDao.java)

시간대 계산을 서버 공통 시계에 두고, 매퍼에는 이미 확정된 UTC 범위를 전달한다.

```java
import java.time.Instant;
import org.apache.ibatis.annotations.Param;

public interface RoomDao {
	// ... 기존 조회 생략
	List<RoomSnapshot.Seat> listSeats(@Param("roomId") UUID roomId, @Param("viewerId") UUID viewerId,
			@Param("from") Instant from, @Param("to") Instant to); // 추가
	Optional<String> findPinnedNotice(UUID roomId);
	// ... 기존 쓰기 생략
}
```
