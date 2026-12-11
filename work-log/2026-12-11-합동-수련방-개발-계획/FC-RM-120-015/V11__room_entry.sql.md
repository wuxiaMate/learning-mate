# V11__room_entry.sql

[원본 파일](../../../backend/src/main/resources/db/migration/V11__room_entry.sql)

입장 행을 만들 당시 멤버와 연결한다. 이전 참여 중 활성 멤버와 매칭되는 행을 역채우고 멤버 가입 활동을 허용한다.

```sql
-- 추가 · 기존 활성 입장과 지속 멤버십 연결
UPDATE room_participations p
JOIN room_members m ON m.active_room_id = p.room_id AND m.user_id = p.user_id
SET p.member_id = m.id
WHERE p.left_at IS NULL;
```
