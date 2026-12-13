# RoomDao.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomDao.java)

시간 경계를 받아 오래된 로그를 삭제하는 매퍼 메서드를 추가한다.

```java
@Mapper
public interface RoomDao {
    // ... 기존 구현 생략
    void deleteActivitiesBefore(@Param("cutoff") Instant cutoff);
}
```
