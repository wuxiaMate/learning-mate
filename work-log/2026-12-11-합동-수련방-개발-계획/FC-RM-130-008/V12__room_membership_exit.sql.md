# V12__room_membership_exit.sql

[원본 파일](../../../backend/src/main/resources/db/migration/V12__room_membership_exit.sql)

접속 종료 사유 QUIT과 방 멤버 탈퇴 로그를 저장하도록 제약을 확장했다.

```sql
-- 추가 · 접속 종료와 함께 멤버십을 그만둔 경우
ALTER TABLE room_participations
    DROP CHECK ck_room_participations_leave_reason,
    ADD CONSTRAINT ck_room_participations_leave_reason CHECK (
        leave_reason IN ('LEFT', 'DISCONNECTED', 'ROOM_CLOSED', 'WITHDRAWN', 'QUIT')
    );
```
