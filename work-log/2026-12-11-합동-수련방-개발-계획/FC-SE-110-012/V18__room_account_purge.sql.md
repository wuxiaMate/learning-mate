# V18__room_account_purge.sql

[원본 파일](../../../backend/src/main/resources/db/migration/V18__room_account_purge.sql)

닫힌 방에 남아 있던 방장 계정과 활동 작성자 참조를 계정 영구 삭제 시 비운다. 방과 공유 기록은 계속 보관한다.

```sql
ALTER TABLE study_rooms
    DROP FOREIGN KEY fk_study_rooms_host,
    MODIFY COLUMN host_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    ADD CONSTRAINT fk_study_rooms_current_host FOREIGN KEY (host_id) REFERENCES users (id) ON DELETE SET NULL;

ALTER TABLE room_activity_logs
    DROP FOREIGN KEY fk_room_activity_logs_user,
    ADD CONSTRAINT fk_room_activity_logs_actor FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE SET NULL;
```
