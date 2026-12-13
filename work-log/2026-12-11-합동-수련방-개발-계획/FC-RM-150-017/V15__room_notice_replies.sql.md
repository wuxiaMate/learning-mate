# V15__room_notice_replies.sql

[원본 파일](../../../backend/src/main/resources/db/migration/V15__room_notice_replies.sql)

답변을 공지와 작성 멤버에 연결하고 숨김 답변을 제외한 시간순 조회 인덱스를 추가한다.

```sql
CREATE TABLE room_notice_replies (
    -- ... 키 및 답변 본문 열 생략
    created_at DATETIME(6) NOT NULL,
    deleted_at DATETIME(6),
    CONSTRAINT fk_room_replies_notice FOREIGN KEY (notice_id) REFERENCES room_notices (id) ON DELETE CASCADE,
    CONSTRAINT fk_room_replies_author FOREIGN KEY (author_member_id) REFERENCES room_members (id) ON DELETE SET NULL,
    INDEX ix_room_replies_notice (notice_id, deleted_at, created_at, id)
);
```
