ALTER TABLE study_rooms
    ADD COLUMN category VARCHAR(20) NOT NULL DEFAULT 'CERTIFICATE',
    ADD COLUMN goal_minutes SMALLINT NOT NULL DEFAULT 240,
    ADD COLUMN password_hash VARCHAR(100),
    ADD COLUMN description VARCHAR(200),
    ADD COLUMN nickname_rule VARCHAR(60),
    ALTER COLUMN capacity SET DEFAULT 12,
    DROP CHECK ck_study_rooms_capacity,
    ADD CONSTRAINT ck_study_rooms_capacity CHECK (capacity BETWEEN 2 AND 30),
    ADD CONSTRAINT ck_study_rooms_category CHECK (category IN (
        'CERTIFICATE', 'LANGUAGE', 'CIVIL_SERVICE', 'NCS_JOB', 'CODING', 'SELF_GROWTH'
    )),
    ADD CONSTRAINT ck_study_rooms_goal CHECK (goal_minutes BETWEEN 60 AND 960 AND goal_minutes % 60 = 0);

CREATE INDEX ix_study_rooms_list ON study_rooms (status, category, created_at);

CREATE TABLE room_members (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    room_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    user_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    nickname VARCHAR(12) NOT NULL,
    nickname_lower VARCHAR(12) GENERATED ALWAYS AS (LOWER(nickname)) VIRTUAL,
    status_message VARCHAR(30),
    display_mode VARCHAR(10) NOT NULL DEFAULT 'PET',
    pet_look VARCHAR(10) NOT NULL DEFAULT 'WHITE',
    joined_at DATETIME(6) NOT NULL,
    last_entered_at DATETIME(6) NOT NULL,
    left_at DATETIME(6),
    leave_reason VARCHAR(16),
    active_room_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin
        GENERATED ALWAYS AS (CASE WHEN left_at IS NULL THEN room_id END) VIRTUAL,
    version INT NOT NULL DEFAULT 0,
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_room_members PRIMARY KEY (id),
    CONSTRAINT fk_room_members_room FOREIGN KEY (room_id) REFERENCES study_rooms (id) ON DELETE RESTRICT,
    CONSTRAINT fk_room_members_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT ck_room_members_nickname CHECK (CHAR_LENGTH(nickname) BETWEEN 2 AND 12),
    CONSTRAINT ck_room_members_display CHECK (display_mode IN ('CAMERA', 'PET')),
    CONSTRAINT ck_room_members_pet_look CHECK (pet_look IN ('WHITE', 'GOLD', 'INK')),
    CONSTRAINT ck_room_members_leave_reason CHECK (leave_reason IN ('QUIT', 'WITHDRAWN', 'ROOM_CLOSED')),
    CONSTRAINT ck_room_members_left CHECK ((left_at IS NULL) = (leave_reason IS NULL)),
    CONSTRAINT uk_room_members_nickname UNIQUE (active_room_id, nickname_lower),
    CONSTRAINT uk_room_members_user UNIQUE (active_room_id, user_id),
    INDEX ix_room_members_user (user_id, left_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

-- Keep each open room's host and users whose legacy presence is still active.
INSERT INTO room_members (id, room_id, user_id, nickname, joined_at, last_entered_at)
SELECT UUID(), legacy.room_id, legacy.user_id, u.nickname, MIN(legacy.joined_at), MAX(legacy.joined_at)
FROM (
    SELECT id AS room_id, host_id AS user_id, created_at AS joined_at
    FROM study_rooms WHERE status = 'OPEN'
    UNION ALL
    SELECT p.room_id, p.user_id, p.joined_at
    FROM room_participations p
    JOIN study_rooms r ON r.id = p.room_id AND r.status = 'OPEN'
    WHERE p.left_at IS NULL
) legacy
JOIN users u ON u.id = legacy.user_id
GROUP BY legacy.room_id, legacy.user_id, u.nickname;
