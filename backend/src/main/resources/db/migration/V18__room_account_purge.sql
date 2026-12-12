ALTER TABLE study_rooms
    DROP FOREIGN KEY fk_study_rooms_host,
    MODIFY COLUMN host_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    ADD CONSTRAINT fk_study_rooms_current_host FOREIGN KEY (host_id) REFERENCES users (id) ON DELETE SET NULL;

ALTER TABLE room_activity_logs
    DROP FOREIGN KEY fk_room_activity_logs_user,
    ADD CONSTRAINT fk_room_activity_logs_actor FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE SET NULL;
