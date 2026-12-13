# RoomDao.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomDao.java)

방 생성과 재요청 조회, 방장·공지·활동 저장을 위한 매퍼 계약을 제공한다.

```java
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface RoomDao {
	// ... 목록 조회 생략
	Optional<RoomSummary> findCreated(@Param("viewerId") UUID viewerId, @Param("requestKey") UUID requestKey); // 추가
	void insertRoom(Creation room);
	// ... 방장·첫 공지·활동 저장 선언 생략
}
```
