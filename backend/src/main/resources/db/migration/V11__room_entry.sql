ALTER TABLE room_participations
    ADD COLUMN member_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    ADD CONSTRAINT fk_room_participations_member FOREIGN KEY (member_id) REFERENCES room_members (id) ON DELETE RESTRICT;

UPDATE room_participations p
JOIN room_members m ON m.active_room_id = p.room_id AND m.user_id = p.user_id
SET p.member_id = m.id
WHERE p.left_at IS NULL;

ALTER TABLE room_activity_logs
    DROP CHECK ck_room_activity_logs_type,
    ADD CONSTRAINT ck_room_activity_logs_type CHECK (type IN (
        'ROOM_CREATED', 'MEMBER_JOINED', 'JOINED', 'LEFT', 'SHARE_ON', 'SHARE_OFF', 'INVITE_REISSUED',
        'HOST_CHANGED', 'ROOM_UPDATED', 'DISCONNECTED', 'RECONNECTED', 'ROOM_CLOSED'
    ));
