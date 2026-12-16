# RoomDao.xml

[원본 파일](../../../backend/src/main/resources/mapper/RoomDao.xml)

입장 추적이 사라진 경우 종료되지 않은 오래된 행을 찾는다.

```xml
<mapper namespace="com.wuxiamate.room.RoomDao">
  <select id="findEntriesOlderThan" resultType="com.wuxiamate.room.RoomDao$EntryRef">
    SELECT id, room_id, user_id FROM room_participations
    WHERE left_at IS NULL AND joined_at &lt;= #{cutoff}
  </select>
  <!-- ... 이전 종료 사유 조회 생략 -->
</mapper>
```
