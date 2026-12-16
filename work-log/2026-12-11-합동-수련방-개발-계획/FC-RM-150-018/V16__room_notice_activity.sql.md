# V16__room_notice_activity.sql

[원본 파일](../../../backend/src/main/resources/db/migration/V16__room_notice_activity.sql)

방 활동의 허용 이벤트에 공지 등록을 추가한다. 기존 이벤트가 담긴 행을 유지한다.

```sql
ALTER TABLE room_activity_logs
    DROP CHECK ck_room_activity_logs_type,
    ADD CONSTRAINT ck_room_activity_logs_type CHECK (type IN (
        'ROOM_CREATED', 'MEMBER_JOINED', 'MEMBER_QUIT', 'JOINED', 'LEFT', 'SHARE_ON', 'SHARE_OFF',
        'INVITE_REISSUED', 'HOST_CHANGED', 'ROOM_UPDATED', 'NOTICE_POSTED', 'DISCONNECTED',
        'RECONNECTED', 'ROOM_CLOSED'
    ));
```
