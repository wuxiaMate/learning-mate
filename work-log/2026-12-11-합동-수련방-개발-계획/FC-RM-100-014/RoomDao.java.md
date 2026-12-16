# RoomDao.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomDao.java)

로그인 사용자를 기준으로 공개 방 목록과 화면에 필요한 집계 정보를 조회한다.

```java
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface RoomDao {
	List<RoomSummary> list(@Param("viewerId") UUID viewerId, @Param("category") RoomCategory category); // 추가
}
```
