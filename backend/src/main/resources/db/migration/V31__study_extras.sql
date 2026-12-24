-- 사용자가 모르는 개념을 적어 AI로 만든 추가 학습자료. 만든 사람만 본다.
-- 단원 번호는 study_materials처럼 출제기준 판마다 달라 판의 시작일을 함께 둔다.
CREATE TABLE study_extras (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL PRIMARY KEY,
    user_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    target_code VARCHAR(10) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    stage TINYINT NOT NULL,
    edition_from DATE NOT NULL,
    unit_key VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    question VARCHAR(200) NOT NULL,
    status VARCHAR(10) NOT NULL DEFAULT 'CREATING',
    title VARCHAR(100),
    steps JSON,
    prompt_version VARCHAR(40),
    created_at DATETIME(6) NOT NULL,
    KEY idx_study_extra_unit (user_id, target_code, stage, edition_from, unit_key, created_at),
    CONSTRAINT fk_study_extra_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CHECK (status IN ('CREATING','READY','FAILED'))
);
