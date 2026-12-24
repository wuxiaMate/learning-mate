-- 정보처리기사 두루마리에서 실제로 저장한 계획만 추적한다.
CREATE TABLE study_plan_progress (
    plan_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL PRIMARY KEY,
    stage TINYINT NOT NULL,
    study_mode VARCHAR(10) NOT NULL,
    unit_key VARCHAR(40) NOT NULL,
    instruction VARCHAR(600) NOT NULL,
    outcome VARCHAR(12) NOT NULL DEFAULT 'AUTO',
    score TINYINT UNSIGNED,
    weak_subject VARCHAR(12),
    CONSTRAINT fk_study_plan FOREIGN KEY (plan_id) REFERENCES plans(id) ON DELETE CASCADE,
    CHECK (stage IN (1, 2)),
    CHECK (score IS NULL OR score <= 100),
    CHECK (outcome IN ('AUTO','DONE','RETRY'))
);

CREATE TABLE study_plan_revisions (
    plan_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    version INT NOT NULL,
    change_kind VARCHAR(10) NOT NULL,
    changed_at DATETIME(6) NOT NULL,
    title VARCHAR(100) NOT NULL,
    starts_at DATETIME(6) NOT NULL,
    ends_at DATETIME(6) NOT NULL,
    target_minutes SMALLINT NOT NULL,
    subject_name VARCHAR(100),
    exam_name VARCHAR(100),
    color_key VARCHAR(10) NOT NULL,
    PRIMARY KEY (plan_id, version),
    CONSTRAINT fk_study_revision FOREIGN KEY (plan_id) REFERENCES study_plan_progress(plan_id) ON DELETE CASCADE
);
