# V13__room_presence_expiry.sql

[원본 파일](../../../backend/src/main/resources/db/migration/V13__room_presence_expiry.sql)

활성 참여 행의 시작 시각 범위 조회에 인덱스를 추가한다.

```sql
-- 추가
CREATE INDEX ix_room_participations_expiry ON room_participations (left_at, joined_at);
```
