ALTER TABLE study_rooms
    ADD COLUMN created_by CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    ADD COLUMN creation_key CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    ADD CONSTRAINT fk_study_rooms_creator FOREIGN KEY (created_by) REFERENCES users (id) ON DELETE SET NULL,
    ADD CONSTRAINT uk_study_rooms_creation UNIQUE (created_by, creation_key);

CREATE TABLE room_notices (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    room_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    author_member_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    body VARCHAR(300) NOT NULL,
    pinned BOOLEAN NOT NULL DEFAULT FALSE,
    version INT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    deleted_at DATETIME(6),
    CONSTRAINT pk_room_notices PRIMARY KEY (id),
    CONSTRAINT fk_room_notices_room FOREIGN KEY (room_id) REFERENCES study_rooms (id) ON DELETE RESTRICT,
    CONSTRAINT fk_room_notices_author FOREIGN KEY (author_member_id) REFERENCES room_members (id) ON DELETE SET NULL,
    CONSTRAINT ck_room_notices_body CHECK (CHAR_LENGTH(body) BETWEEN 1 AND 300),
    CONSTRAINT ck_room_notices_pinned_boolean CHECK (pinned IN (0, 1)),
    INDEX ix_room_notices_room (room_id, deleted_at, pinned, created_at DESC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;
