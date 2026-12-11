# RoomDao.xml

[원본 파일](../../../backend/src/main/resources/mapper/RoomDao.xml)

방에 관계없이 90일을 넘긴 로그만 정리한다. 경계 시각과 같거나 더 최근 로그는 유지한다.

```xml
<delete id="deleteActivitiesBefore">
    DELETE FROM room_activity_logs WHERE created_at &lt; #{cutoff}
</delete>
```
