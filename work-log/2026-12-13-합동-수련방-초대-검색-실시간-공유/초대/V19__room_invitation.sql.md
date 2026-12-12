# V19__room_invitation.sql

[원본 파일](../../../backend/src/main/resources/db/migration/V19__room_invitation.sql)

방마다 현재 코드와 만료 시각을 저장한다. 고유 인덱스로 다른 방과 코드가 겹치지 않게 했다. 과거 참여 기록은 바꾸지 않는다.

## 주요 구현

```sql
-- 추가
ALTER TABLE study_rooms
    ADD COLUMN invite_code CHAR(12) CHARACTER SET ascii COLLATE ascii_bin,
    ADD COLUMN invite_expires_at TIMESTAMP(6) NULL,
    ADD UNIQUE INDEX uq_study_rooms_invite_code (invite_code);
```
