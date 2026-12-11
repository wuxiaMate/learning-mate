# RoomDao.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomDao.java)

공지의 방과 버전을 찾고, 고정 또는 숨김 상태를 저장하는 매퍼 메서드를 제공한다.

```java
@Mapper
public interface RoomDao {
    // ... 기존 메서드 생략
    Optional<Integer> findNoticeVersion(@Param("roomId") UUID roomId, @Param("id") UUID id);

    void updateNoticePin(@Param("id") UUID id, @Param("pinned") boolean pinned, @Param("now") Instant now);

    void hideNotice(@Param("id") UUID id, @Param("now") Instant now);
}
```
