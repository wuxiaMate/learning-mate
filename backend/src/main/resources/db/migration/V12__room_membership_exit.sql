ALTER TABLE room_participations
    DROP CHECK ck_room_participations_leave_reason,
    ADD CONSTRAINT ck_room_participations_leave_reason CHECK (
        leave_reason IN ('LEFT', 'DISCONNECTED', 'ROOM_CLOSED', 'WITHDRAWN', 'QUIT')
    );

ALTER TABLE room_activity_logs
    DROP CHECK ck_room_activity_logs_type,
    ADD CONSTRAINT ck_room_activity_logs_type CHECK (type IN (
        'ROOM_CREATED', 'MEMBER_JOINED', 'MEMBER_QUIT', 'JOINED', 'LEFT', 'SHARE_ON', 'SHARE_OFF',
        'INVITE_REISSUED', 'HOST_CHANGED', 'ROOM_UPDATED', 'DISCONNECTED', 'RECONNECTED', 'ROOM_CLOSED'
    ));
