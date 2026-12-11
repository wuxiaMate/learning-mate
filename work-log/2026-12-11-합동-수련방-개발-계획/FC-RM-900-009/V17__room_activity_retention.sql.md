# V17__room_activity_retention.sql

[원본 파일](../../../backend/src/main/resources/db/migration/V17__room_activity_retention.sql)

방 ID 없이도 오래된 로그를 시간 범위로 찾을 수 있게 인덱스를 추가한다.

```sql
CREATE INDEX ix_room_activity_logs_created ON room_activity_logs (created_at);
```
