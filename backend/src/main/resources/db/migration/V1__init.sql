-- LearningMate 초기 스키마 (MySQL 8.4 / InnoDB).
-- PK에 사용하는 UUIDv7은 앱에서 생성하고 문자열로 저장한다.
-- DATETIME(6)은 UTC, 날짜 전용 값은 서비스 시간대(Asia/Seoul) 기준 DATE.
-- 컬럼의 기본 비교는 코드 포인트 기준이며 무호 중복만 소문자 키를 사용한다.

-- =====================================================================
-- 계정
-- =====================================================================

CREATE TABLE users (
    id            CHAR(36) CHARACTER SET ascii COLLATE ascii_bin         NOT NULL,
    nickname      VARCHAR(12)  NOT NULL,
    nickname_lower VARCHAR(12) GENERATED ALWAYS AS (LOWER(nickname)) VIRTUAL,
    sect_code     VARCHAR(20)  NOT NULL DEFAULT 'HWASAN',
    role          VARCHAR(10)  NOT NULL DEFAULT 'USER',
    status        VARCHAR(12)  NOT NULL DEFAULT 'ACTIVE',
    withdrawn_at  DATETIME(6),
    created_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT ck_users_nickname_length CHECK (char_length(nickname) BETWEEN 2 AND 12),
    CONSTRAINT ck_users_sect_code CHECK (sect_code IN ('HWASAN')),
    CONSTRAINT ck_users_role      CHECK (role IN ('USER', 'ADMIN')),
    CONSTRAINT ck_users_status    CHECK (status IN ('ACTIVE', 'WITHDRAWN')),
    -- 탈퇴 신청 중일 때만 탈퇴 시각 존재, 복구 시 둘 다 원복
    CONSTRAINT ck_users_withdrawn CHECK ((status = 'WITHDRAWN') = (withdrawn_at IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin COMMENT='서비스 사용자 (무호·문파·탈퇴 상태)';
-- 무호는 대소문자 무시 중복 불가 ("Hwa" = "hwa") → 409 NICKNAME_TAKEN
CREATE UNIQUE INDEX uk_users_nickname_lower ON users (nickname_lower);


CREATE TABLE social_accounts (
    id                CHAR(36) CHARACTER SET ascii COLLATE ascii_bin          NOT NULL,
    user_id           CHAR(36) CHARACTER SET ascii COLLATE ascii_bin          NOT NULL,
    provider          VARCHAR(20)   NOT NULL,
    provider_user_id  VARCHAR(100)  NOT NULL,
    email             VARCHAR(255),
    last_login_at     DATETIME(6)   NOT NULL,
    created_at        DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_social_accounts PRIMARY KEY (id),
    CONSTRAINT fk_social_accounts_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT,
    -- 소셜 계정 하나 = 계정 하나: 사용자당 로그인 수단 1개, 같은 소셜 계정으로 두 계정 불가
    CONSTRAINT uk_social_accounts_user          UNIQUE (user_id),
    CONSTRAINT uk_social_accounts_provider_user UNIQUE (provider, provider_user_id),
    CONSTRAINT ck_social_accounts_provider CHECK (provider IN ('GOOGLE', 'KAKAO', 'NAVER'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin COMMENT='로그인 수단. 소셜 계정 하나 = 계정 하나';


-- 동의 이력 (추가만), 현재 상태 = 사용자·종류별 최신 행
CREATE TABLE user_terms_agreements (
    id             CHAR(36) CHARACTER SET ascii COLLATE ascii_bin         NOT NULL,
    user_id        CHAR(36) CHARACTER SET ascii COLLATE ascii_bin         NOT NULL,
    terms_type     VARCHAR(20)  NOT NULL,
    terms_version  VARCHAR(20)  NOT NULL,
    agreed         BOOLEAN      NOT NULL,
    decided_at     DATETIME(6)  NOT NULL,
    CONSTRAINT pk_user_terms_agreements PRIMARY KEY (id),
    CONSTRAINT fk_user_terms_agreements_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT ck_user_terms_agreements_type CHECK (terms_type IN ('SERVICE', 'PRIVACY', 'AGE_14', 'MARKETING')),
    -- 필수 약관은 동의 행만, 거부·철회는 마케팅만
    CONSTRAINT ck_user_terms_agreements_required_agreed CHECK (terms_type = 'MARKETING' OR agreed)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin COMMENT='약관 동의 이력 (추가만)';
CREATE INDEX ix_user_terms_agreements_latest ON user_terms_agreements (user_id, terms_type, decided_at DESC);


-- 사용자와 1:1, 가입 시 함께 생성
CREATE TABLE user_settings (
    user_id         CHAR(36) CHARACTER SET ascii COLLATE ascii_bin         NOT NULL,
    training_setup  JSON        NOT NULL DEFAULT (JSON_OBJECT()),
    version         INT          NOT NULL DEFAULT 0,
    updated_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_user_settings PRIMARY KEY (user_id),
    CONSTRAINT fk_user_settings_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_user_settings_training_setup_object CHECK (JSON_TYPE(training_setup) = 'OBJECT')
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin COMMENT='사용자 설정 (1:1). 마지막 수련 환경';


-- 목표 변경일마다 1행, 특정 날짜의 목표 = effective_from <= 그날 중 가장 늦은 행
CREATE TABLE user_daily_goals (
    id              CHAR(36) CHARACTER SET ascii COLLATE ascii_bin         NOT NULL,
    user_id         CHAR(36) CHARACTER SET ascii COLLATE ascii_bin         NOT NULL,
    goal_minutes    SMALLINT     NOT NULL,
    effective_from  DATE         NOT NULL,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_user_daily_goals PRIMARY KEY (id),
    CONSTRAINT fk_user_daily_goals_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT uk_user_daily_goals_user_day UNIQUE (user_id, effective_from),
    CONSTRAINT ck_user_daily_goals_minutes CHECK (goal_minutes BETWEEN 60 AND 1440)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin COMMENT='하루 순공 목표 이력 (날짜별)';


-- =====================================================================
-- 분류 (과목 · 시험)
-- =====================================================================

-- 과목은 하드 삭제, 참조하던 계획·기록의 subject_id는 SET NULL
CREATE TABLE subjects (
    id          CHAR(36) CHARACTER SET ascii COLLATE ascii_bin         NOT NULL,
    user_id     CHAR(36) CHARACTER SET ascii COLLATE ascii_bin         NOT NULL,
    name        VARCHAR(40)  NOT NULL,
    color_key   VARCHAR(10)  NOT NULL DEFAULT 'PINE',
    sort_order  INT          NOT NULL DEFAULT 0,
    created_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_subjects PRIMARY KEY (id),
    CONSTRAINT fk_subjects_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT,
    -- 대소문자를 구분하는 과목 이름 (예: DB와 db)
    CONSTRAINT uk_subjects_user_name UNIQUE (user_id, name),
    CONSTRAINT ck_subjects_color_key CHECK (color_key IN ('PINE', 'CRIMSON', 'SAND', 'INK'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin COMMENT='과목 (하드 삭제)';


-- 시험은 숨김 삭제(deleted_at), 지난 기록에 시험 이름 유지
CREATE TABLE exams (
    id          CHAR(36) CHARACTER SET ascii COLLATE ascii_bin         NOT NULL,
    user_id     CHAR(36) CHARACTER SET ascii COLLATE ascii_bin         NOT NULL,
    name        VARCHAR(40)  NOT NULL,
    exam_date   DATE         NOT NULL,
    created_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    deleted_at  DATETIME(6),
    CONSTRAINT pk_exams PRIMARY KEY (id),
    CONSTRAINT fk_exams_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin COMMENT='시험 · 비무 D-Day (soft delete)';
-- "다가오는 시험": exam_date >= 오늘(한국 날짜)
CREATE INDEX ix_exams_user_upcoming ON exams (user_id, deleted_at, exam_date);


CREATE TABLE exam_subjects (
    exam_id     CHAR(36) CHARACTER SET ascii COLLATE ascii_bin         NOT NULL,
    subject_id  CHAR(36) CHARACTER SET ascii COLLATE ascii_bin         NOT NULL,
    created_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_exam_subjects PRIMARY KEY (exam_id, subject_id),
    CONSTRAINT fk_exam_subjects_exam    FOREIGN KEY (exam_id)    REFERENCES exams (id)    ON DELETE CASCADE,
    CONSTRAINT fk_exam_subjects_subject FOREIGN KEY (subject_id) REFERENCES subjects (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin COMMENT='시험 × 과목 연결';
CREATE INDEX ix_exam_subjects_subject ON exam_subjects (subject_id);


-- =====================================================================
-- 계획
-- =====================================================================

-- 반복 규칙, 저장 시 종료일까지의 plans 행을 같은 트랜잭션에서 일괄 생성
CREATE TABLE plan_series (
    id                CHAR(36) CHARACTER SET ascii COLLATE ascii_bin          NOT NULL,
    user_id           CHAR(36) CHARACTER SET ascii COLLATE ascii_bin          NOT NULL,
    title             VARCHAR(100)  NOT NULL,
    subject_id        CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    exam_id           CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    color_key         VARCHAR(10)   NOT NULL,
    start_minute      SMALLINT      NOT NULL,
    duration_minutes  SMALLINT      NOT NULL,
    target_minutes    SMALLINT      NOT NULL,
    repeat_type       VARCHAR(10)   NOT NULL,
    weekdays          JSON,
    starts_on         DATE          NOT NULL,
    ends_on           DATE          NOT NULL,
    version           INT           NOT NULL DEFAULT 0,
    created_at        DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at        DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    deleted_at        DATETIME(6),
    CONSTRAINT pk_plan_series PRIMARY KEY (id),
    CONSTRAINT fk_plan_series_user    FOREIGN KEY (user_id)    REFERENCES users (id)    ON DELETE RESTRICT,
    CONSTRAINT fk_plan_series_subject FOREIGN KEY (subject_id) REFERENCES subjects (id) ON DELETE SET NULL,
    CONSTRAINT fk_plan_series_exam    FOREIGN KEY (exam_id)    REFERENCES exams (id)    ON DELETE RESTRICT,
    CONSTRAINT ck_plan_series_color_key CHECK (color_key IN ('RED', 'ORANGE', 'YELLOW', 'GREEN', 'BLUE', 'NAVY', 'PURPLE', 'BLACK')),
    CONSTRAINT ck_plan_series_start_minute     CHECK (start_minute BETWEEN 0 AND 1439),
    CONSTRAINT ck_plan_series_duration_minutes CHECK (duration_minutes BETWEEN 1 AND 1440),
    CONSTRAINT ck_plan_series_target_minutes   CHECK (target_minutes BETWEEN 1 AND duration_minutes),
    CONSTRAINT ck_plan_series_repeat_type      CHECK (repeat_type IN ('DAILY', 'WEEKLY')),
    -- WEEKLY일 때만 요일(1=월 … 7=일) 존재
    CONSTRAINT ck_plan_series_weekdays CHECK (
        (repeat_type = 'DAILY' AND weekdays IS NULL)
        OR (repeat_type = 'WEEKLY'
            AND weekdays IS NOT NULL
            AND JSON_TYPE(weekdays) = 'ARRAY'
            AND JSON_LENGTH(weekdays) BETWEEN 1 AND 7
            AND JSON_CONTAINS(JSON_ARRAY(1, 2, 3, 4, 5, 6, 7), weekdays))
    ),
    -- 종료일은 필수, 시작일부터 최대 1년
    CONSTRAINT ck_plan_series_period CHECK (ends_on >= starts_on AND ends_on <= TIMESTAMPADD(DAY, 365, starts_on))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin COMMENT='반복 계획 규칙';
CREATE INDEX ix_plan_series_subject ON plan_series (subject_id);


-- 수련 일정의 한 칸, 자정을 넘을 수 있어 시각(DATETIME(6))으로 저장
CREATE TABLE plans (
    id                    CHAR(36) CHARACTER SET ascii COLLATE ascii_bin          NOT NULL,
    user_id               CHAR(36) CHARACTER SET ascii COLLATE ascii_bin          NOT NULL,
    series_id             CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    occurrence_date       DATE,
    detached              BOOLEAN       NOT NULL DEFAULT false,
    subject_id            CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    exam_id               CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    title                 VARCHAR(100)  NOT NULL,
    color_key             VARCHAR(10)   NOT NULL,
    starts_at             DATETIME(6)   NOT NULL,
    ends_at               DATETIME(6)   NOT NULL,
    target_minutes        SMALLINT      NOT NULL,
    pushed_by_session_id  CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,          -- FK는 focus_sessions 생성 후 추가 (아래)
    version               INT           NOT NULL DEFAULT 0,
    created_at            DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at            DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    deleted_at            DATETIME(6),
    CONSTRAINT pk_plans PRIMARY KEY (id),
    CONSTRAINT fk_plans_user    FOREIGN KEY (user_id)    REFERENCES users (id)       ON DELETE RESTRICT,
    CONSTRAINT fk_plans_series  FOREIGN KEY (series_id)  REFERENCES plan_series (id),
    CONSTRAINT fk_plans_subject FOREIGN KEY (subject_id) REFERENCES subjects (id)    ON DELETE SET NULL,
    CONSTRAINT fk_plans_exam    FOREIGN KEY (exam_id)    REFERENCES exams (id)       ON DELETE RESTRICT,
    CONSTRAINT ck_plans_color_key CHECK (color_key IN ('RED', 'ORANGE', 'YELLOW', 'GREEN', 'BLUE', 'NAVY', 'PURPLE', 'BLACK')),
    CONSTRAINT ck_plans_time_range CHECK (ends_at > starts_at AND ends_at <= TIMESTAMPADD(HOUR, 24, starts_at)),
    -- 목표 순공은 계획 시간 이내 (프론트 검사와 동일)
    CONSTRAINT ck_plans_target_minutes CHECK (
        target_minutes >= 1 AND TIMESTAMPADD(MINUTE, target_minutes, starts_at) <= ends_at
    ),
    CONSTRAINT ck_plans_series_occurrence CHECK ((series_id IS NULL) = (occurrence_date IS NULL)),
    -- 삭제된 행도 포함, 규칙 수정 후 재생성 시 "이 날만 지운" 계획 부활 방지
    CONSTRAINT uk_plans_series_occurrence UNIQUE (series_id, occurrence_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin COMMENT='수련 일정의 계획 한 칸';
-- 계획 쓰기 트랜잭션은 사용자 행을 먼저 잠그고 [starts_at, ends_at) 겹침을 검사한다.
CREATE INDEX ix_plans_user_range ON plans (user_id, deleted_at, starts_at, ends_at);
CREATE INDEX ix_plans_subject ON plans (subject_id);


-- =====================================================================
-- 수련 세션
-- =====================================================================

CREATE TABLE focus_sessions (
    id                  CHAR(36) CHARACTER SET ascii COLLATE ascii_bin          NOT NULL,
    user_id             CHAR(36) CHARACTER SET ascii COLLATE ascii_bin          NOT NULL,
    round_no            INT           NOT NULL,
    client_key          CHAR(36) CHARACTER SET ascii COLLATE ascii_bin          NOT NULL,
    kind                VARCHAR(12)   NOT NULL,
    title               VARCHAR(100)  NOT NULL,
    subject_id          CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    exam_id             CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    plan_id             CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    target_seconds      INT,
    place_code          VARCHAR(20)   NOT NULL,
    current_state       VARCHAR(10)   NOT NULL,
    state_changed_at    DATETIME(6)   NOT NULL,
    status              VARCHAR(10)   NOT NULL DEFAULT 'ACTIVE',
    active_user_id      CHAR(36) CHARACTER SET ascii COLLATE ascii_bin
        GENERATED ALWAYS AS (CASE WHEN status = 'ACTIVE' THEN user_id END) VIRTUAL,
    end_reason          VARCHAR(16),
    client_app_version  VARCHAR(40),
    client_platform     VARCHAR(20),
    client_device_id    VARCHAR(36)   NOT NULL,
    started_at          DATETIME(6)   NOT NULL,
    ended_at            DATETIME(6),
    last_seen_at        DATETIME(6)   NOT NULL,
    focus_seconds       INT,
    away_seconds        INT,
    unknown_seconds     INT,
    paused_seconds      INT,
    away_count          INT,
    -- 목표 초과 순공 = max(순공 − 목표, 0), 폐관 수련만, DB 계산
    overflow_seconds    INT GENERATED ALWAYS AS (
        CASE WHEN kind = 'SECLUSION' AND focus_seconds IS NOT NULL
             THEN GREATEST(focus_seconds - target_seconds, 0)
        END
    ) STORED,
    -- 집중률(%) = 순공 × 100 ÷ (순공 + 이탈 + 판정 불가), 내림, 일시정지는 분모 제외, DB 계산
    focus_rate          SMALLINT GENERATED ALWAYS AS (
        CASE WHEN focus_seconds + away_seconds + unknown_seconds > 0
             THEN (focus_seconds * 100) DIV (focus_seconds + away_seconds + unknown_seconds)
        END
    ) STORED,
    calc_version        SMALLINT,
    calculated_at       DATETIME(6),
    version             INT           NOT NULL DEFAULT 0,
    created_at          DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at          DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_focus_sessions PRIMARY KEY (id),
    CONSTRAINT fk_focus_sessions_user    FOREIGN KEY (user_id)    REFERENCES users (id)    ON DELETE RESTRICT,
    CONSTRAINT fk_focus_sessions_subject FOREIGN KEY (subject_id) REFERENCES subjects (id) ON DELETE SET NULL,
    CONSTRAINT fk_focus_sessions_exam    FOREIGN KEY (exam_id)    REFERENCES exams (id)    ON DELETE RESTRICT,
    CONSTRAINT fk_focus_sessions_plan    FOREIGN KEY (plan_id)    REFERENCES plans (id)    ON DELETE RESTRICT,
    -- 입관 재시도 멱등 (같은 키면 같은 세션 반환)
    CONSTRAINT uk_focus_sessions_client_key UNIQUE (user_id, client_key),
    -- 화면 번호 "제 37회 수련", 입관 시 MAX(round_no) + 1
    CONSTRAINT uk_focus_sessions_round_no   UNIQUE (user_id, round_no),
    CONSTRAINT ck_focus_sessions_kind          CHECK (kind IN ('SECLUSION', 'BREATHING')),
    CONSTRAINT ck_focus_sessions_place_code    CHECK (place_code IN ('CAVE', 'CHAMBER', 'WATERFALL', 'PLUM', 'YARD', 'PAVILION')),
    CONSTRAINT ck_focus_sessions_current_state CHECK (current_state IN ('FOCUS', 'AWAY', 'UNKNOWN', 'PAUSED')),
    CONSTRAINT ck_focus_sessions_status        CHECK (status IN ('ACTIVE', 'ENDED', 'DISCARDED')),
    CONSTRAINT ck_focus_sessions_end_reason    CHECK (end_reason IN ('USER', 'PAUSE_TIMEOUT', 'CONNECTION_LOST')),
    CONSTRAINT ck_focus_sessions_platform      CHECK (client_platform IN ('PC_WEB', 'MOBILE_WEB')),
    -- 폐관 수련만 목표(1~180분) 존재
    CONSTRAINT ck_focus_sessions_target CHECK (
        (kind = 'SECLUSION' AND target_seconds IS NOT NULL AND target_seconds BETWEEN 60 AND 10800)
        OR (kind = 'BREATHING' AND target_seconds IS NULL)
    ),
    CONSTRAINT ck_focus_sessions_active_not_ended CHECK ((status = 'ACTIVE') = (ended_at IS NULL)),
    CONSTRAINT ck_focus_sessions_ended_after_start CHECK (ended_at IS NULL OR ended_at >= started_at),
    -- 결과 없는 종료 세션 방지
    CONSTRAINT ck_focus_sessions_ended_has_result CHECK (
        status <> 'ENDED'
        OR (focus_seconds IS NOT NULL AND calc_version IS NOT NULL AND end_reason IS NOT NULL)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin COMMENT='수련 한 회차 (폐관 수련 · 운기 조식)';
-- 사용자당 진행 중 세션 1개 (두 탭에서 동시에 입관해도 하나만 → 409 SESSION_ALREADY_ACTIVE)
CREATE UNIQUE INDEX uk_focus_sessions_one_active ON focus_sessions (active_user_id);
-- 수련록 · 통계 · 기록 찾기
CREATE INDEX ix_focus_sessions_user_started ON focus_sessions (user_id, started_at DESC);
CREATE INDEX ix_focus_sessions_plan ON focus_sessions (plan_id);
CREATE INDEX ix_focus_sessions_subject ON focus_sessions (subject_id);
-- 매분 정리 작업: 연결 끊김 1시간, 일시정지 1시간
CREATE INDEX ix_focus_sessions_active_last_seen ON focus_sessions (status, last_seen_at);
CREATE INDEX ix_focus_sessions_active_paused ON focus_sessions (status, current_state, state_changed_at);

-- plans ↔ focus_sessions 상호 참조 → 두 테이블 생성 후 FK 추가
-- (탈퇴 정리 시 plans.pushed_by_session_id 먼저 비운 뒤 삭제, 둘 다 RESTRICT)
ALTER TABLE plans
    ADD CONSTRAINT fk_plans_pushed_by_session
    FOREIGN KEY (pushed_by_session_id) REFERENCES focus_sessions (id) ON DELETE RESTRICT;


-- 수련 일지 (원본, 추가만), UPDATE·DELETE 금지
CREATE TABLE session_events (
    id           CHAR(36) CHARACTER SET ascii COLLATE ascii_bin         NOT NULL,
    session_id   CHAR(36) CHARACTER SET ascii COLLATE ascii_bin         NOT NULL,
    event_id     CHAR(36) CHARACTER SET ascii COLLATE ascii_bin         NOT NULL,
    seq          INT          NOT NULL,
    type         VARCHAR(20)  NOT NULL,
    source       VARCHAR(10)  NOT NULL,
    reason       VARCHAR(20),
    occurred_at  DATETIME(6)  NOT NULL,   -- 프론트 시계 (계산 기준)
    payload      JSON,                   -- AI 진단값만. 이미지·영상 금지
    created_at   DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),  -- 서버가 받은 시각
    CONSTRAINT pk_session_events PRIMARY KEY (id),
    CONSTRAINT fk_session_events_session FOREIGN KEY (session_id) REFERENCES focus_sessions (id) ON DELETE CASCADE,
    -- 같은 이벤트를 다시 보내도 한 번만 저장 (이미 있으면 200)
    CONSTRAINT uk_session_events_event_id UNIQUE (session_id, event_id),
    CONSTRAINT uk_session_events_seq      UNIQUE (session_id, seq),
    CONSTRAINT ck_session_events_type   CHECK (type IN ('START', 'FOCUS', 'AWAY', 'UNKNOWN', 'PAUSE', 'GOAL_REACHED', 'END')),
    CONSTRAINT ck_session_events_source CHECK (source IN ('USER', 'AI', 'SYSTEM', 'RECOVERY')),
    CONSTRAINT ck_session_events_reason CHECK (reason IN (
        'LOW_LIGHT', 'OCCLUDED', 'CAMERA_LOST', 'OTHER',   -- UNKNOWN 사유
        'OFFLINE', 'CONNECTION_GAP', 'HIDDEN'             -- PAUSE 사유
    )),
    CONSTRAINT ck_session_events_unknown_reason CHECK (type <> 'UNKNOWN' OR reason IS NOT NULL)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin COMMENT='수련 일지 원본 (추가만)';
-- 계산은 (occurred_at, seq) 순
CREATE INDEX ix_session_events_timeline ON session_events (session_id, occurred_at, seq);


-- 계산된 구간 (원본 아님, 재계산 시 세션 단위로 삭제 후 재생성)
CREATE TABLE focus_segments (
    id          CHAR(36) CHARACTER SET ascii COLLATE ascii_bin         NOT NULL,
    session_id  CHAR(36) CHARACTER SET ascii COLLATE ascii_bin         NOT NULL,
    seq         INT          NOT NULL,
    state       VARCHAR(10)  NOT NULL,
    reason      VARCHAR(20),
    started_at  DATETIME(6)  NOT NULL,   -- 초 단위로 내림
    ended_at    DATETIME(6)  NOT NULL,   -- 초 단위로 내림
    seconds     INT          NOT NULL,
    CONSTRAINT pk_focus_segments PRIMARY KEY (id),
    CONSTRAINT fk_focus_segments_session FOREIGN KEY (session_id) REFERENCES focus_sessions (id) ON DELETE CASCADE,
    CONSTRAINT uk_focus_segments_seq UNIQUE (session_id, seq),
    CONSTRAINT ck_focus_segments_state  CHECK (state IN ('FOCUS', 'AWAY', 'UNKNOWN', 'PAUSED')),
    CONSTRAINT ck_focus_segments_reason CHECK (reason IN (
        'LOW_LIGHT', 'OCCLUDED', 'CAMERA_LOST', 'OTHER',
        'OFFLINE', 'CONNECTION_GAP', 'HIDDEN'
    )),
    CONSTRAINT ck_focus_segments_range CHECK (ended_at >= started_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin COMMENT='이벤트로 계산한 상태 구간 (다시 만들 수 있음)';


-- =====================================================================
-- 성장 (내공 · 경지)
-- =====================================================================

-- 사용자와 1:1, 내공은 원장 합계의 캐시 (불일치 시 원장 기준)
CREATE TABLE user_growth (
    user_id      CHAR(36) CHARACTER SET ascii COLLATE ascii_bin         NOT NULL,
    inner_power  BIGINT       NOT NULL DEFAULT 0,
    realm_code   VARCHAR(20)  NOT NULL DEFAULT 'SAMRYU',
    version      INT          NOT NULL DEFAULT 0,
    updated_at   DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_user_growth PRIMARY KEY (user_id),
    CONSTRAINT fk_user_growth_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_user_growth_inner_power CHECK (inner_power >= 0),
    CONSTRAINT ck_user_growth_realm_code CHECK (realm_code IN (
        'SAMRYU', 'IRYU', 'ILRYU', 'JEOLJEONG', 'CHOJEOLJEONG', 'HWAGYEONG', 'HYEONGYEONG', 'SAENGSAGYEONG'
    ))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin COMMENT='내공 잔액 · 경지 (1:1, 원장 합계의 캐시)';


-- 출관 보상 판정, 세션당 1건 (중복 지급 방지 1차 방어선)
CREATE TABLE session_rewards (
    id            CHAR(36) CHARACTER SET ascii COLLATE ascii_bin          NOT NULL,
    session_id    CHAR(36) CHARACTER SET ascii COLLATE ascii_bin          NOT NULL,
    user_id       CHAR(36) CHARACTER SET ascii COLLATE ascii_bin          NOT NULL,
    status        VARCHAR(14)   NOT NULL,
    amount        INT           NOT NULL,
    base_minutes  INT           NOT NULL,
    multiplier    NUMERIC(3,2)  NOT NULL,
    goal_reached  BOOLEAN       NOT NULL DEFAULT false,
    penalized     BOOLEAN       NOT NULL DEFAULT false,
    reason_code   VARCHAR(30),
    rule_version  VARCHAR(20)   NOT NULL,
    calc_input    JSON         NOT NULL,
    version       INT           NOT NULL DEFAULT 0,
    created_at    DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at    DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_session_rewards PRIMARY KEY (id),
    CONSTRAINT fk_session_rewards_session FOREIGN KEY (session_id) REFERENCES focus_sessions (id) ON DELETE RESTRICT,
    CONSTRAINT fk_session_rewards_user    FOREIGN KEY (user_id)    REFERENCES users (id)          ON DELETE RESTRICT,
    CONSTRAINT uk_session_rewards_session UNIQUE (session_id),
    CONSTRAINT ck_session_rewards_status CHECK (status IN ('GRANTED', 'NOT_ELIGIBLE')),
    CONSTRAINT ck_session_rewards_reason_code CHECK (reason_code IN ('BELOW_MIN_FOCUS', 'SESSION_DISCARDED')),
    CONSTRAINT ck_session_rewards_amount CHECK (amount >= 0),
    -- 지급량 0이면 GRANTED가 아닌 NOT_ELIGIBLE
    CONSTRAINT ck_session_rewards_amount_status CHECK ((status = 'GRANTED') = (amount > 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin COMMENT='출관 보상 판정 (세션당 1건)';
-- 무인 성장 화면 "내공 획득 내역"
CREATE INDEX ix_session_rewards_user_created ON session_rewards (user_id, created_at DESC);


-- 내공 원장 (추가만), 사용자별 합계 = 정확한 내공, 잘못된 지급은 음수 항목으로 정정
CREATE TABLE inner_power_ledger (
    id                 CHAR(36) CHARACTER SET ascii COLLATE ascii_bin          NOT NULL,
    user_id            CHAR(36) CHARACTER SET ascii COLLATE ascii_bin          NOT NULL,
    entry_type         VARCHAR(20)   NOT NULL,
    amount             INT           NOT NULL,
    session_reward_id  CHAR(36) CHARACTER SET ascii COLLATE ascii_bin          NOT NULL,
    initial_session_reward_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin
        GENERATED ALWAYS AS (CASE WHEN entry_type = 'SESSION_REWARD' THEN session_reward_id END) VIRTUAL,
    memo               VARCHAR(200),
    created_at         DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_inner_power_ledger PRIMARY KEY (id),
    CONSTRAINT fk_inner_power_ledger_user   FOREIGN KEY (user_id)           REFERENCES users (id)           ON DELETE RESTRICT,
    CONSTRAINT fk_inner_power_ledger_reward FOREIGN KEY (session_reward_id) REFERENCES session_rewards (id) ON DELETE RESTRICT,
    CONSTRAINT ck_inner_power_ledger_entry_type CHECK (entry_type IN ('SESSION_REWARD', 'REWARD_ADJUST')),
    CONSTRAINT ck_inner_power_ledger_amount CHECK (amount <> 0),
    -- 재판정 조정이면 사유 필수
    CONSTRAINT ck_inner_power_ledger_adjust_memo CHECK (entry_type <> 'REWARD_ADJUST' OR memo IS NOT NULL)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin COMMENT='내공 원장 (추가만)';
-- 이중 지급 2차 방어선: 판정 1건에 지급 항목은 1줄
CREATE UNIQUE INDEX uk_inner_power_ledger_reward_once ON inner_power_ledger (initial_session_reward_id);
CREATE INDEX ix_inner_power_ledger_user_created ON inner_power_ledger (user_id, created_at DESC);  -- 내 내역
CREATE INDEX ix_inner_power_ledger_created ON inner_power_ledger (created_at);                     -- 오늘·이번 달 랭킹


-- =====================================================================
-- 문파 (합동 수련방)
-- =====================================================================

-- 필요할 때 여는 방, 마지막 사람이 나가면 닫히고 재개방 없음
CREATE TABLE study_rooms (
    id          CHAR(36) CHARACTER SET ascii COLLATE ascii_bin         NOT NULL,
    host_id     CHAR(36) CHARACTER SET ascii COLLATE ascii_bin         NOT NULL,
    name        VARCHAR(40)  NOT NULL,
    capacity    SMALLINT     NOT NULL DEFAULT 6,
    status      VARCHAR(10)  NOT NULL DEFAULT 'OPEN',
    closed_at   DATETIME(6),
    version     INT          NOT NULL DEFAULT 0,
    created_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_study_rooms PRIMARY KEY (id),
    CONSTRAINT fk_study_rooms_host FOREIGN KEY (host_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT ck_study_rooms_capacity CHECK (capacity BETWEEN 2 AND 6),
    CONSTRAINT ck_study_rooms_status   CHECK (status IN ('OPEN', 'CLOSED')),
    CONSTRAINT ck_study_rooms_closed   CHECK ((status = 'CLOSED') = (closed_at IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin COMMENT='합동 수련방';


-- 초대 코드 (재발급 이력 포함), 한 번 쓴 코드 재사용 금지
CREATE TABLE room_invites (
    id          CHAR(36) CHARACTER SET ascii COLLATE ascii_bin         NOT NULL,
    room_id     CHAR(36) CHARACTER SET ascii COLLATE ascii_bin         NOT NULL,
    code        CHAR(6)      NOT NULL,
    issued_by   CHAR(36) CHARACTER SET ascii COLLATE ascii_bin         NOT NULL,
    expires_at  DATETIME(6)  NOT NULL,   -- 발급 + 24시간
    live_room_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin
        GENERATED ALWAYS AS (CASE WHEN revoked_at IS NULL THEN room_id END) VIRTUAL,
    revoked_at  DATETIME(6),             -- 재발급 또는 방 닫힘 시 기록
    created_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_room_invites PRIMARY KEY (id),
    CONSTRAINT fk_room_invites_room   FOREIGN KEY (room_id)   REFERENCES study_rooms (id) ON DELETE RESTRICT,
    CONSTRAINT fk_room_invites_issuer FOREIGN KEY (issued_by) REFERENCES users (id)       ON DELETE RESTRICT,
    CONSTRAINT uk_room_invites_code UNIQUE (code),
    -- "HWZ-24X" → "HWZ24X"  정규화 저장 (프론트 invitationCode()와 동일)
    CONSTRAINT ck_room_invites_code_format CHECK (REGEXP_LIKE(code, '^[A-Z0-9]{6}$', 'c'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin COMMENT='초대 코드 (재발급 이력 포함)';
-- 방마다 살아 있는 코드는 1개
CREATE UNIQUE INDEX uk_room_invites_one_live ON room_invites (live_room_id);


-- 방 입장 기록 (입장 1회 = 1행), 재입장 시 새 행 + 영상 공유 동의 재요청
CREATE TABLE room_participations (
    id                  CHAR(36) CHARACTER SET ascii COLLATE ascii_bin         NOT NULL,
    room_id             CHAR(36) CHARACTER SET ascii COLLATE ascii_bin         NOT NULL,
    user_id             CHAR(36) CHARACTER SET ascii COLLATE ascii_bin         NOT NULL,
    invite_id           CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,         -- 방을 만든 사람은 NULL
    video_consented_at  DATETIME(6),
    joined_at           DATETIME(6)  NOT NULL,
    left_at             DATETIME(6),  -- NULL이면 지금 방 안
    present_user_id     CHAR(36) CHARACTER SET ascii COLLATE ascii_bin
        GENERATED ALWAYS AS (CASE WHEN left_at IS NULL THEN user_id END) VIRTUAL,
    leave_reason        VARCHAR(16),
    CONSTRAINT pk_room_participations PRIMARY KEY (id),
    CONSTRAINT fk_room_participations_room   FOREIGN KEY (room_id)   REFERENCES study_rooms (id)  ON DELETE RESTRICT,
    CONSTRAINT fk_room_participations_user   FOREIGN KEY (user_id)   REFERENCES users (id)        ON DELETE RESTRICT,
    CONSTRAINT fk_room_participations_invite FOREIGN KEY (invite_id) REFERENCES room_invites (id) ON DELETE RESTRICT,
    CONSTRAINT ck_room_participations_leave_reason CHECK (leave_reason IN ('LEFT', 'DISCONNECTED', 'ROOM_CLOSED', 'WITHDRAWN')),
    CONSTRAINT ck_room_participations_left CHECK ((left_at IS NULL) = (leave_reason IS NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin COMMENT='방 입장 기록 (입장 1회 = 1행)';
-- 한 번에 한 방만 참여 가능
CREATE UNIQUE INDEX uk_room_participations_one_room ON room_participations (present_user_id);
-- 방 안 사람 수 (정원 검사)
CREATE INDEX ix_room_participations_room_present ON room_participations (room_id, left_at);


-- 방 활동 (추가만), 매일 새벽 90일 지난 행 삭제
CREATE TABLE room_activity_logs (
    id          CHAR(36) CHARACTER SET ascii COLLATE ascii_bin         NOT NULL,
    room_id     CHAR(36) CHARACTER SET ascii COLLATE ascii_bin         NOT NULL,
    user_id     CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,         -- 시스템 이벤트면 NULL
    type        VARCHAR(20)  NOT NULL,
    payload     JSON,
    created_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_room_activity_logs PRIMARY KEY (id),
    CONSTRAINT fk_room_activity_logs_room FOREIGN KEY (room_id) REFERENCES study_rooms (id) ON DELETE RESTRICT,
    CONSTRAINT fk_room_activity_logs_user FOREIGN KEY (user_id) REFERENCES users (id)       ON DELETE RESTRICT,
    CONSTRAINT ck_room_activity_logs_type CHECK (type IN (
        'ROOM_CREATED', 'JOINED', 'LEFT', 'SHARE_ON', 'SHARE_OFF', 'INVITE_REISSUED',
        'HOST_CHANGED', 'ROOM_UPDATED', 'DISCONNECTED', 'RECONNECTED', 'ROOM_CLOSED'
    ))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin COMMENT='방 활동 로그 (90일 보관)';
CREATE INDEX ix_room_activity_logs_room_created ON room_activity_logs (room_id, created_at DESC);


-- =====================================================================
-- 로그인 세션 저장소 (Spring Session JDBC)
-- spring.session.jdbc.initialize-schema=never → 이 마이그레이션에서 생성
--
-- Spring Session JDBC의 MySQL 스키마를 소문자 테이블 이름으로 사용
-- 만료 세션 정리는 Spring Session이 자동 처리
-- =====================================================================

CREATE TABLE spring_session (
    primary_id             CHAR(36)      NOT NULL,
    session_id             CHAR(36)      NOT NULL,
    creation_time          BIGINT        NOT NULL,
    last_access_time       BIGINT        NOT NULL,
    max_inactive_interval  INT           NOT NULL,
    expiry_time            BIGINT        NOT NULL,
    principal_name         VARCHAR(100),
    CONSTRAINT spring_session_pk PRIMARY KEY (primary_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

CREATE UNIQUE INDEX spring_session_ix1 ON spring_session (session_id);
CREATE INDEX spring_session_ix2 ON spring_session (expiry_time);
CREATE INDEX spring_session_ix3 ON spring_session (principal_name);

CREATE TABLE spring_session_attributes (
    session_primary_id  CHAR(36)      NOT NULL,
    attribute_name      VARCHAR(200)  NOT NULL,
    attribute_bytes     BLOB         NOT NULL,
    CONSTRAINT spring_session_attributes_pk PRIMARY KEY (session_primary_id, attribute_name),
    CONSTRAINT spring_session_attributes_fk FOREIGN KEY (session_primary_id)
        REFERENCES spring_session (primary_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;
