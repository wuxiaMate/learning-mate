# RoomDao.java

[원본 파일](../../../backend/src/main/java/com/wuxiamate/room/RoomDao.java)

답변을 해당 공지와 멤버 ID에 연결하고 삭제 전에 소속과 작성자를 찾는다.

```java
@Mapper
public interface RoomDao {
    // ... 기존 구현 생략
    Optional<RoomNoticeService.ReplyAuthor> findReplyAuthor(@Param("roomId") UUID roomId,
            @Param("noticeId") UUID noticeId, @Param("id") UUID id);

    void hideNoticeReply(@Param("id") UUID id, @Param("now") Instant now);
}
```
