# V9__room_directory.sql

[원본 파일](../../../backend/src/main/resources/db/migration/V9__room_directory.sql)

방 목록에 필요한 방 분류, 공개 카드 정보, 영속 멤버를 추가한다. 기존 열린 방장과 활성 참석자를 멤버로 옮긴다.

```sql
-- 추가 · 열린 방을 분류별로 조회
CREATE INDEX ix_study_rooms_list ON study_rooms (status, category, created_at);
```
