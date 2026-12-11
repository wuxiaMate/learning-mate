# RoomDao.xml

[원본 파일](../../../backend/src/main/resources/mapper/RoomDao.xml)

작성자 조회는 요청으로 들어온 방·공지·답변이 모두 일치하고 숨김 상태가 아닐 때만 반환한다.

```xml
<select id="findReplyAuthor" resultType="com.wuxiamate.room.RoomNoticeService$ReplyAuthor">
    SELECT a.id, m.user_id AS author_user_id
    FROM room_notices n
    JOIN room_notice_replies a ON a.notice_id = n.id
    LEFT JOIN room_members m ON m.id = a.author_member_id
    WHERE n.room_id = #{roomId} AND n.id = #{noticeId} AND a.id = #{id}
        AND n.deleted_at IS NULL AND a.deleted_at IS NULL
</select>
```
