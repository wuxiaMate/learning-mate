# RoomDao.xml

[원본 파일](../../../backend/src/main/resources/mapper/RoomDao.xml)

종료되지 않은 참여 행의 동의만 변경한다.

```xml
<update id="updateParticipationConsent">
  UPDATE room_participations SET video_consented_at = #{consentedAt}
  WHERE id = #{id} AND left_at IS NULL
</update>
```
