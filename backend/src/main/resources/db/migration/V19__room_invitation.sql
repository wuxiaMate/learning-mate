ALTER TABLE study_rooms
    ADD COLUMN invite_code CHAR(12) CHARACTER SET ascii COLLATE ascii_bin,
    ADD COLUMN invite_expires_at TIMESTAMP(6) NULL,
    ADD UNIQUE INDEX uq_study_rooms_invite_code (invite_code);
