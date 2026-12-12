# V14__remove_room_invites.sql

[원본 파일](../../../backend/src/main/resources/db/migration/V14__remove_room_invites.sql)

참여 이력에서 초대 코드 외래 키와 열을 제거하고 초대 코드 테이블을 삭제한다. 방, 멤버, 입장·퇴장 시각, 퇴장 사유는 유지한다.

```sql
ALTER TABLE room_participations
    DROP FOREIGN KEY fk_room_participations_invite,
    DROP COLUMN invite_id;

DROP TABLE room_invites;
```
