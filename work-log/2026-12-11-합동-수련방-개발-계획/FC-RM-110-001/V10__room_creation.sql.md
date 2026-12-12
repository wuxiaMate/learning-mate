# V10__room_creation.sql

[원본 파일](../../../backend/src/main/resources/db/migration/V10__room_creation.sql)

생성자와 재시도 키 조합을 유일하게 유지하고 첫 공지를 담을 테이블을 추가했다.

```sql
-- 추가 · 같은 생성 요청 재실행 방지
ALTER TABLE study_rooms
    ADD COLUMN created_by CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    ADD COLUMN creation_key CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    ADD CONSTRAINT fk_study_rooms_creator FOREIGN KEY (created_by) REFERENCES users (id) ON DELETE SET NULL,
    ADD CONSTRAINT uk_study_rooms_creation UNIQUE (created_by, creation_key);
```
