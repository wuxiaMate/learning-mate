# RoomDao.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomDao.java)

위임 후보 확인과 새 방장 저장, 방장 변경 로그의 매퍼 계약이다.

```java
public interface RoomDao {
	// ... 기존 조회 생략
	Optional<UUID> lockTargetUser(@Param("roomId") UUID roomId, @Param("memberId") UUID memberId);
	void updateHost(@Param("roomId") UUID roomId, @Param("hostId") UUID hostId, @Param("now") Instant now); // 추가
	// ... 기존 기록 생략
}
```
