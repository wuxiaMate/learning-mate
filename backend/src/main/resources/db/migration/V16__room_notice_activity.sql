ALTER TABLE room_activity_logs
    DROP CHECK ck_room_activity_logs_type,
    ADD CONSTRAINT ck_room_activity_logs_type CHECK (type IN (
        'ROOM_CREATED', 'MEMBER_JOINED', 'MEMBER_QUIT', 'JOINED', 'LEFT', 'SHARE_ON', 'SHARE_OFF',
        'INVITE_REISSUED', 'HOST_CHANGED', 'ROOM_UPDATED', 'NOTICE_POSTED', 'DISCONNECTED',
        'RECONNECTED', 'ROOM_CLOSED'
    ));
