# RoomDao.xml

[원본 파일](../../../backend/src/main/resources/mapper/RoomDao.xml)

설정과 방 버전을 한 행에서 갱신한다.

```xml
<update id="updateSettings">
  UPDATE study_rooms
  SET name = #{name}, category = #{category}, goal_minutes = #{goalMinutes}, capacity = #{capacity},
      description = #{description}, nickname_rule = #{nicknameRule}, password_hash = #{passwordHash},
      updated_at = #{now}, version = version + 1
  WHERE id = #{roomId}
</update>
```
