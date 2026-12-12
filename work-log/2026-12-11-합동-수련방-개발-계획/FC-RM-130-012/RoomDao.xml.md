# RoomDao.xml

[원본 파일](../../../backend/src/main/resources/mapper/RoomDao.xml)

방 닉네임을 읽고 시각이 같은 활동을 ID로 정렬한다. 커서는 같은 방으로 제한한다.

```xml
<select id="listActivities" resultType="com.wuxiamate.room.RoomActivityService$Item">
  <!-- ... 활동과 닉네임 컬럼 생략 -->
  ORDER BY l.created_at DESC, l.id DESC
  LIMIT #{limit}
</select>
```
