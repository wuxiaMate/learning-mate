-- 단원별 학습 자료. 같은 시험을 준비하는 모든 사용자가 함께 본다.
-- unit_key는 계획(study_plan_progress.unit_key)과 같은 값이고, 단원 번호는 출제기준 판마다 달라 판의 시작일을 함께 둔다.
CREATE TABLE study_materials (
    target_code VARCHAR(10) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    stage TINYINT NOT NULL,
    edition_from DATE NOT NULL,
    unit_key VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    unit_name VARCHAR(100) NOT NULL,
    steps JSON NOT NULL,
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (target_code, stage, edition_from, unit_key)
);
