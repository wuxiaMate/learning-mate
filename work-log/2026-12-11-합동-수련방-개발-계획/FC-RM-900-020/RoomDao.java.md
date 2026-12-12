# RoomDao.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomDao.java)

미접속 방장과 최근 멤버 후보를 조회하고 변경 직전 자격을 다시 검사하는 계약을 제공한다.

```java
@Mapper
public interface RoomDao {
    // ... 기존 구현 생략
    List<UUID> findInactiveHostRooms(@Param("cutoff") Instant cutoff);

    boolean isHostInactive(@Param("roomId") UUID roomId, @Param("cutoff") Instant cutoff);

    List<UUID> findRecentHostCandidates(@Param("roomId") UUID roomId, @Param("cutoff") Instant cutoff);
}
```
