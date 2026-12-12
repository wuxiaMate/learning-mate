CREATE TABLE room_notice_replies (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    notice_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    author_member_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    body VARCHAR(200) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    deleted_at DATETIME(6),
    CONSTRAINT pk_room_notice_replies PRIMARY KEY (id),
    CONSTRAINT fk_room_replies_notice FOREIGN KEY (notice_id) REFERENCES room_notices (id) ON DELETE CASCADE,
    CONSTRAINT fk_room_replies_author FOREIGN KEY (author_member_id) REFERENCES room_members (id) ON DELETE SET NULL,
    CONSTRAINT ck_room_replies_body CHECK (CHAR_LENGTH(body) BETWEEN 1 AND 200),
    INDEX ix_room_replies_notice (notice_id, deleted_at, created_at, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;
