# RoomDao.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomDao.java)

이전 종료 사유와 연결 추적에서 빠진 오래된 활성 입장을 조회한다.

```java
public interface RoomDao {
  // ... 기존 조회 생략
  List<EntryRef> findEntriesOlderThan(@Param("cutoff") Instant cutoff);
  Optional<String> findLastLeaveReason(@Param("roomId") UUID roomId, @Param("userId") UUID userId);
  // ... 기존 조회 생략
}
```
