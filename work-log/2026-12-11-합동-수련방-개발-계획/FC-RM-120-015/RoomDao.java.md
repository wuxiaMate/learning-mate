# RoomDao.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomDao.java)

일관된 입장 처리를 위해 방 잠금, 활성 멤버·입장 조회와 신규 참여 기록 저장을 제공한다.

```java
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface RoomDao {
	// ... 기존 저장·조회 생략
	Optional<RoomRow> lockRoom(UUID roomId); // 추가

	Optional<RoomEntry.Member> findMember(@Param("roomId") UUID roomId, @Param("userId") UUID userId);

	Optional<ActiveParticipation> findActiveParticipation(UUID userId);
	// ... 입장 저장과 DTO 선언 생략
}
```
