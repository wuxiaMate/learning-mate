# RoomDao.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomDao.java)

방에 속하는 활동 커서와 활동 페이지를 조회한다.

```java
public interface RoomDao {
  // ... 기존 메서드 생략
  Optional<RoomActivityService.Key> activityKey(@Param("roomId") UUID roomId, @Param("id") UUID id);
  List<RoomActivityService.Item> listActivities(@Param("roomId") UUID roomId,
      @Param("before") RoomActivityService.Key before, @Param("limit") int limit);
}
```
