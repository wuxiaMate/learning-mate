# RoomDao.xml

[원본 파일](../../../backend/src/main/resources/mapper/RoomDao.xml)

고정 상태 업데이트와 숨김 삭제 시 수정 시각과 버전도 변경한다.

```xml
<update id="updateNoticePin">
    UPDATE room_notices SET pinned = #{pinned}, version = version + 1, updated_at = #{now} WHERE id = #{id}
</update>

<update id="hideNotice">
    UPDATE room_notices SET deleted_at = #{now}, updated_at = #{now}, version = version + 1 WHERE id = #{id}
</update>
```
