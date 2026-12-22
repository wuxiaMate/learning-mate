-- 사용자가 완료로 표시한 단원의 학습 자료(material)와 기출 유형 문제(questions). 표시를 취소하면 행을 지운다.
-- 단원 번호는 study_materials처럼 출제기준 판마다 달라 판의 시작일을 함께 둔다.
CREATE TABLE study_completions (
    user_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    target_code VARCHAR(10) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    stage TINYINT NOT NULL,
    edition_from DATE NOT NULL,
    unit_key VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    part VARCHAR(10) NOT NULL,
    completed_at DATETIME(6) NOT NULL,
    PRIMARY KEY (user_id, target_code, stage, edition_from, unit_key, part),
    CONSTRAINT fk_study_completion_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CHECK (part IN ('material','questions'))
);
