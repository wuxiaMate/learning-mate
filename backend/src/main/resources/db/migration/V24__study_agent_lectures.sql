-- 시험·종류·공부방법별로 미리 조사한 공부법과 참고한 글의 출처. 글 본문은 저장하지 않는다.
CREATE TABLE study_methods (
    target_code VARCHAR(10) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    stage TINYINT NOT NULL,
    study_mode VARCHAR(10) NOT NULL,
    content JSON,
    sources JSON,
    prompt_version VARCHAR(40),
    researched_at DATETIME(6),
    attempted_at DATETIME(6) NOT NULL,
    PRIMARY KEY (target_code, stage, study_mode)
);

-- 과목별 유튜브 검색 결과. 같은 검색어의 최근 행이 현재 추천이고, video_id가 비면 맞는 영상이 없었다는 뜻이다.
CREATE TABLE study_lectures (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL PRIMARY KEY,
    query VARCHAR(120) NOT NULL,
    video_id VARCHAR(20) CHARACTER SET ascii COLLATE ascii_bin NOT NULL DEFAULT '',
    title VARCHAR(200) NOT NULL DEFAULT '',
    channel_title VARCHAR(200) NOT NULL DEFAULT '',
    duration_seconds INT NOT NULL DEFAULT 0,
    view_count BIGINT NOT NULL DEFAULT 0,
    available BOOLEAN NOT NULL DEFAULT TRUE,
    searched_at DATETIME(6) NOT NULL,
    checked_at DATETIME(6) NOT NULL,
    UNIQUE KEY uk_study_lectures_query_video (query, video_id)
);

-- 담은 뒤에도 미리보기와 같은 할 일을 보여 주기 위한 안내 문구와 시간 배분
ALTER TABLE study_plan_progress ADD COLUMN guide JSON;

-- 담은 계획에 붙은 강의와 이어 볼 구간
CREATE TABLE study_plan_lectures (
    plan_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL PRIMARY KEY,
    lecture_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    start_seconds INT NOT NULL,
    end_seconds INT NOT NULL,
    CONSTRAINT fk_study_plan_lecture_plan FOREIGN KEY (plan_id) REFERENCES study_plan_progress(plan_id) ON DELETE CASCADE,
    CONSTRAINT fk_study_plan_lecture_lecture FOREIGN KEY (lecture_id) REFERENCES study_lectures(id),
    CONSTRAINT ck_study_plan_lecture_range CHECK (start_seconds >= 0 AND end_seconds > start_seconds)
);

-- 같은 완료 요청이 다시 와도 한 번만 저장
CREATE TABLE study_curriculum_saves (
    user_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    request_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    plan_count INT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (user_id, request_id),
    CONSTRAINT fk_study_curriculum_save_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);
