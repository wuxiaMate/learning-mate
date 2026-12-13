# RoomDao.xml

[원본 파일](../../../backend/src/main/resources/mapper/RoomDao.xml)

현재 방장과 30일 기준을 넘긴 멤버를 후보에서 제외한다. 후보 순서를 무작위로 생성한다.

```xml
<select id="findRecentHostCandidates" resultType="java.util.UUID">
    SELECT m.user_id
    FROM room_members m
    JOIN study_rooms r ON r.id = m.active_room_id
    JOIN users u ON u.id = m.user_id AND u.status = 'ACTIVE'
    WHERE m.active_room_id = #{roomId} AND m.user_id &lt;&gt; r.host_id AND m.last_entered_at &gt;= #{cutoff}
    ORDER BY RAND()
</select>
```
