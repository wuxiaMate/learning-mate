# RoomDao.xml

[원본 파일](../../../backend/src/main/resources/mapper/RoomDao.xml)

숨김 공지와 답변을 제외하고 공지는 고정·최신순, 답변은 작성순으로 반환한다.

```xml
<select id="listNotices" resultType="com.wuxiamate.room.RoomNoticeService$NoticeRow">
    SELECT n.id, COALESCE(m.nickname, '탈퇴한 멤버') AS author, n.body AS text, n.pinned, n.created_at, n.version
    FROM room_notices n
    LEFT JOIN room_members m ON m.id = n.author_member_id
    WHERE n.room_id = #{roomId} AND n.deleted_at IS NULL
    ORDER BY n.pinned DESC, n.created_at DESC, n.id DESC
</select>
```
