# RoomDao.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomDao.java)

방 단위로 공지와 연결된 답변을 조회하는 매퍼 계약이다.

```java
@Mapper
public interface RoomDao {
    // ... 기존 구현 생략
    List<RoomNoticeService.NoticeRow> listNotices(UUID roomId);
    List<RoomNoticeService.Reply> listNoticeReplies(UUID roomId);
}
```
