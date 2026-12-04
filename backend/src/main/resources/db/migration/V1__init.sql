-- =====================================================================
-- V1: LearningMate 첫 스키마 (00 ERD v0.6 · docs/backend/00-erd.md)
--
-- Flyway가 서버를 띄울 때 한 번만 실행해요. 실행 기록은 flyway_schema_history 테이블에 남아요.
-- 이미 실행된 마이그레이션 파일은 고치지 않아요. 스키마를 바꾸려면 V2__설명.sql 처럼 새 파일을 추가해요.
-- 트랜잭션은 Flyway가 파일 하나를 통째로 묶어 줘서 BEGIN/COMMIT을 쓰지 않아요.
--
-- 규칙 (ERD 3장 · 6장)
--   - PK는 UUIDv7. 앱이 만들어 넣고, SQL로 직접 넣을 때를 위해 DEFAULT uuidv7() (PostgreSQL 18 내장)
--   - 시각은 TIMESTAMPTZ(UTC), 날짜만 있는 값은 DATE(한국 날짜)
--   - enum은 VARCHAR + CHECK. 값을 추가할 때 CHECK 한 줄만 고치면 돼요
--   - FK ON DELETE는 기본 RESTRICT. 예외만 CASCADE / SET NULL (6장)
--   - 이름 규칙: pk_ / fk_ / uk_ / ck_ / ix_ / ex_ + 테이블 + 내용
-- =====================================================================


-- plans 겹침 금지 EXCLUDE 제약에서 uuid(=)와 tstzrange(&&)를 GiST 인덱스 하나로 묶으려고 켜요
CREATE EXTENSION IF NOT EXISTS btree_gist;


-- =====================================================================
-- 4-1. 계정
-- =====================================================================

CREATE TABLE users (
    id            UUID         NOT NULL DEFAULT uuidv7(),
    nickname      VARCHAR(12)  NOT NULL,
    sect_code     VARCHAR(20)  NOT NULL DEFAULT 'HWASAN',
    role          VARCHAR(10)  NOT NULL DEFAULT 'USER',
    status        VARCHAR(12)  NOT NULL DEFAULT 'ACTIVE',
    withdrawn_at  TIMESTAMPTZ,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT ck_users_nickname_length CHECK (char_length(nickname) BETWEEN 2 AND 12),
    CONSTRAINT ck_users_sect_code CHECK (sect_code IN ('HWASAN')),
    CONSTRAINT ck_users_role      CHECK (role IN ('USER', 'ADMIN')),
    CONSTRAINT ck_users_status    CHECK (status IN ('ACTIVE', 'WITHDRAWN')),
    -- 탈퇴 신청 중일 때만 탈퇴 시각이 있어요. 복구하면 둘 다 돌아가요
    CONSTRAINT ck_users_withdrawn CHECK ((status = 'WITHDRAWN') = (withdrawn_at IS NOT NULL))
);
-- 무호는 대소문자만 다른 것도 같은 이름이에요 ("Hwa" = "hwa") → 409 NICKNAME_TAKEN
CREATE UNIQUE INDEX uk_users_nickname_lower ON users (lower(nickname));


CREATE TABLE social_accounts (
    id                UUID          NOT NULL DEFAULT uuidv7(),
    user_id           UUID          NOT NULL,
    provider          VARCHAR(20)   NOT NULL,
    provider_user_id  VARCHAR(100)  NOT NULL,
    email             VARCHAR(255),
    last_login_at     TIMESTAMPTZ   NOT NULL,
    created_at        TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT pk_social_accounts PRIMARY KEY (id),
    CONSTRAINT fk_social_accounts_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT,
    -- 소셜 계정 하나 = 계정 하나 (v0.5): 사용자당 로그인 수단 1개, 같은 소셜 계정으로 두 계정 불가
    CONSTRAINT uk_social_accounts_user          UNIQUE (user_id),
    CONSTRAINT uk_social_accounts_provider_user UNIQUE (provider, provider_user_id),
    CONSTRAINT ck_social_accounts_provider CHECK (provider IN ('GOOGLE', 'KAKAO', 'NAVER'))
);


-- 추가만 하는 동의 이력. 지금 상태 = 사용자·종류별 가장 최근 행
CREATE TABLE user_terms_agreements (
    id             UUID         NOT NULL DEFAULT uuidv7(),
    user_id        UUID         NOT NULL,
    terms_type     VARCHAR(20)  NOT NULL,
    terms_version  VARCHAR(20)  NOT NULL,
    agreed         BOOLEAN      NOT NULL,
    decided_at     TIMESTAMPTZ  NOT NULL,
    CONSTRAINT pk_user_terms_agreements PRIMARY KEY (id),
    CONSTRAINT fk_user_terms_agreements_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT ck_user_terms_agreements_type CHECK (terms_type IN ('SERVICE', 'PRIVACY', 'AGE_14', 'MARKETING')),
    -- 필수 약관은 동의 행만 있어요. 거부·철회는 마케팅만
    CONSTRAINT ck_user_terms_agreements_required_agreed CHECK (terms_type = 'MARKETING' OR agreed)
);
CREATE INDEX ix_user_terms_agreements_latest ON user_terms_agreements (user_id, terms_type, decided_at DESC);


-- 사용자와 1:1. 가입할 때 같이 만들어요
CREATE TABLE user_settings (
    user_id         UUID         NOT NULL,
    training_setup  JSONB        NOT NULL DEFAULT '{}'::jsonb,
    version         INT          NOT NULL DEFAULT 0,
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT pk_user_settings PRIMARY KEY (user_id),
    CONSTRAINT fk_user_settings_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_user_settings_training_setup_object CHECK (jsonb_typeof(training_setup) = 'object')
);


-- 목표를 바꾼 날마다 한 행. 어느 날의 목표 = effective_from <= 그날 중 가장 늦은 행
CREATE TABLE user_daily_goals (
    id              UUID         NOT NULL DEFAULT uuidv7(),
    user_id         UUID         NOT NULL,
    goal_minutes    SMALLINT     NOT NULL,
    effective_from  DATE         NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT pk_user_daily_goals PRIMARY KEY (id),
    CONSTRAINT fk_user_daily_goals_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT uk_user_daily_goals_user_day UNIQUE (user_id, effective_from),
    CONSTRAINT ck_user_daily_goals_minutes CHECK (goal_minutes BETWEEN 60 AND 1440)
);


-- =====================================================================
-- 4-2. 분류 (과목 · 시험)
-- =====================================================================

-- 과목은 하드 삭제해요. 가리키던 계획·기록의 subject_id는 DB가 비워요(SET NULL)
CREATE TABLE subjects (
    id          UUID         NOT NULL DEFAULT uuidv7(),
    user_id     UUID         NOT NULL,
    name        VARCHAR(40)  NOT NULL,
    color_key   VARCHAR(10)  NOT NULL DEFAULT 'PINE',
    sort_order  INT          NOT NULL DEFAULT 0,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT pk_subjects PRIMARY KEY (id),
    CONSTRAINT fk_subjects_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT,
    -- 대소문자를 구분해요 ("DB"와 "db"는 다른 과목). INSERT … ON CONFLICT (user_id, name) DO NOTHING 대상
    CONSTRAINT uk_subjects_user_name UNIQUE (user_id, name),
    CONSTRAINT ck_subjects_color_key CHECK (color_key IN ('PINE', 'CRIMSON', 'SAND', 'INK'))
);


-- 시험은 숨기기만 해요(deleted_at). 지난 기록에는 시험 이름이 남아요
CREATE TABLE exams (
    id          UUID         NOT NULL DEFAULT uuidv7(),
    user_id     UUID         NOT NULL,
    name        VARCHAR(40)  NOT NULL,
    exam_date   DATE         NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    deleted_at  TIMESTAMPTZ,
    CONSTRAINT pk_exams PRIMARY KEY (id),
    CONSTRAINT fk_exams_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT
);
-- "다가오는 시험": exam_date >= 오늘(한국 날짜)
CREATE INDEX ix_exams_user_upcoming ON exams (user_id, exam_date) WHERE deleted_at IS NULL;


CREATE TABLE exam_subjects (
    exam_id     UUID         NOT NULL,
    subject_id  UUID         NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT pk_exam_subjects PRIMARY KEY (exam_id, subject_id),
    CONSTRAINT fk_exam_subjects_exam    FOREIGN KEY (exam_id)    REFERENCES exams (id)    ON DELETE CASCADE,
    CONSTRAINT fk_exam_subjects_subject FOREIGN KEY (subject_id) REFERENCES subjects (id) ON DELETE CASCADE
);
CREATE INDEX ix_exam_subjects_subject ON exam_subjects (subject_id);


-- =====================================================================
-- 4-3. 계획
-- =====================================================================

-- 반복 규칙. 저장할 때 종료일까지의 plans 행을 같은 트랜잭션에서 한 번에 만들어요
CREATE TABLE plan_series (
    id                UUID          NOT NULL DEFAULT uuidv7(),
    user_id           UUID          NOT NULL,
    title             VARCHAR(100)  NOT NULL,
    subject_id        UUID,
    exam_id           UUID,
    color_key         VARCHAR(10)   NOT NULL,
    start_minute      SMALLINT      NOT NULL,
    duration_minutes  SMALLINT      NOT NULL,
    target_minutes    SMALLINT      NOT NULL,
    repeat_type       VARCHAR(10)   NOT NULL,
    weekdays          SMALLINT[],
    starts_on         DATE          NOT NULL,
    ends_on           DATE          NOT NULL,
    version           INT           NOT NULL DEFAULT 0,
    created_at        TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ   NOT NULL DEFAULT now(),
    deleted_at        TIMESTAMPTZ,
    CONSTRAINT pk_plan_series PRIMARY KEY (id),
    CONSTRAINT fk_plan_series_user    FOREIGN KEY (user_id)    REFERENCES users (id)    ON DELETE RESTRICT,
    CONSTRAINT fk_plan_series_subject FOREIGN KEY (subject_id) REFERENCES subjects (id) ON DELETE SET NULL,
    CONSTRAINT fk_plan_series_exam    FOREIGN KEY (exam_id)    REFERENCES exams (id)    ON DELETE RESTRICT,
    CONSTRAINT ck_plan_series_color_key CHECK (color_key IN ('RED', 'ORANGE', 'YELLOW', 'GREEN', 'BLUE', 'NAVY', 'PURPLE', 'BLACK')),
    CONSTRAINT ck_plan_series_start_minute     CHECK (start_minute BETWEEN 0 AND 1439),
    CONSTRAINT ck_plan_series_duration_minutes CHECK (duration_minutes BETWEEN 1 AND 1440),
    CONSTRAINT ck_plan_series_target_minutes   CHECK (target_minutes BETWEEN 1 AND duration_minutes),
    CONSTRAINT ck_plan_series_repeat_type      CHECK (repeat_type IN ('DAILY', 'WEEKLY')),
    -- WEEKLY일 때만 요일(1=월 … 7=일)이 있어요
    CONSTRAINT ck_plan_series_weekdays CHECK (
        (repeat_type = 'DAILY' AND weekdays IS NULL)
        OR (repeat_type = 'WEEKLY'
            AND cardinality(weekdays) BETWEEN 1 AND 7
            AND weekdays <@ '{1,2,3,4,5,6,7}'::smallint[])
    ),
    -- 종료일은 필수, 시작일부터 최대 1년
    CONSTRAINT ck_plan_series_period CHECK (ends_on >= starts_on AND ends_on <= starts_on + 365)
);
CREATE INDEX ix_plan_series_subject ON plan_series (subject_id) WHERE subject_id IS NOT NULL;


-- 수련 일정의 한 칸. 자정을 넘을 수 있어서 시각(TIMESTAMPTZ)으로 저장해요
CREATE TABLE plans (
    id                    UUID          NOT NULL DEFAULT uuidv7(),
    user_id               UUID          NOT NULL,
    series_id             UUID,
    occurrence_date       DATE,
    detached              BOOLEAN       NOT NULL DEFAULT false,
    subject_id            UUID,
    exam_id               UUID,
    title                 VARCHAR(100)  NOT NULL,
    color_key             VARCHAR(10)   NOT NULL,
    starts_at             TIMESTAMPTZ   NOT NULL,
    ends_at               TIMESTAMPTZ   NOT NULL,
    target_minutes        SMALLINT      NOT NULL,
    pushed_by_session_id  UUID,          -- FK는 focus_sessions를 만든 뒤 걸어요 (아래)
    version               INT           NOT NULL DEFAULT 0,
    created_at            TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at            TIMESTAMPTZ   NOT NULL DEFAULT now(),
    deleted_at            TIMESTAMPTZ,
    CONSTRAINT pk_plans PRIMARY KEY (id),
    CONSTRAINT fk_plans_user    FOREIGN KEY (user_id)    REFERENCES users (id)       ON DELETE RESTRICT,
    CONSTRAINT fk_plans_series  FOREIGN KEY (series_id)  REFERENCES plan_series (id) ON DELETE RESTRICT,
    CONSTRAINT fk_plans_subject FOREIGN KEY (subject_id) REFERENCES subjects (id)    ON DELETE SET NULL,
    CONSTRAINT fk_plans_exam    FOREIGN KEY (exam_id)    REFERENCES exams (id)       ON DELETE RESTRICT,
    CONSTRAINT ck_plans_color_key CHECK (color_key IN ('RED', 'ORANGE', 'YELLOW', 'GREEN', 'BLUE', 'NAVY', 'PURPLE', 'BLACK')),
    CONSTRAINT ck_plans_time_range CHECK (ends_at > starts_at AND ends_at - starts_at <= interval '24 hours'),
    -- 목표 순공은 계획 시간 안에서 (프론트 검사와 같아요)
    CONSTRAINT ck_plans_target_minutes CHECK (
        target_minutes >= 1 AND target_minutes * interval '1 minute' <= ends_at - starts_at
    ),
    CONSTRAINT ck_plans_series_occurrence CHECK ((series_id IS NULL) = (occurrence_date IS NULL)),
    -- 지운 행도 포함해서 걸어요. 규칙을 고쳐 다시 만들 때 "이 날만 지운" 계획이 되살아나지 않아요
    CONSTRAINT uk_plans_series_occurrence UNIQUE (series_id, occurrence_date),
    -- 겹치는 계획 0개. 범위는 [시작, 끝)이라 14:00~15:00과 15:00~16:00은 겹치지 않아요.
    -- 출관할 때 여러 계획을 한 번에 뒤로 밀어서, 중간 상태가 아니라 커밋할 때 검사해요.
    -- 이 제약이 만든 GiST 인덱스를 "그날 0시~다음 날 0시와 겹치는 계획" 조회가 그대로 써요.
    CONSTRAINT ex_plans_no_overlap EXCLUDE USING gist (
        user_id WITH =,
        tstzrange(starts_at, ends_at) WITH &&
    ) WHERE (deleted_at IS NULL) DEFERRABLE INITIALLY DEFERRED
);
CREATE INDEX ix_plans_subject ON plans (subject_id) WHERE subject_id IS NOT NULL;


-- =====================================================================
-- 4-4. 수련 세션
-- =====================================================================

CREATE TABLE focus_sessions (
    id                  UUID          NOT NULL DEFAULT uuidv7(),
    user_id             UUID          NOT NULL,
    round_no            INT           NOT NULL,
    client_key          UUID          NOT NULL,
    kind                VARCHAR(12)   NOT NULL,
    title               VARCHAR(100)  NOT NULL,
    subject_id          UUID,
    exam_id             UUID,
    plan_id             UUID,
    target_seconds      INT,
    place_code          VARCHAR(20)   NOT NULL,
    current_state       VARCHAR(10)   NOT NULL,
    state_changed_at    TIMESTAMPTZ   NOT NULL,
    status              VARCHAR(10)   NOT NULL DEFAULT 'ACTIVE',
    end_reason          VARCHAR(16),
    client_app_version  VARCHAR(40),
    client_platform     VARCHAR(20),
    client_device_id    VARCHAR(36)   NOT NULL,
    started_at          TIMESTAMPTZ   NOT NULL,
    ended_at            TIMESTAMPTZ,
    last_seen_at        TIMESTAMPTZ   NOT NULL,
    focus_seconds       INT,
    away_seconds        INT,
    unknown_seconds     INT,
    paused_seconds      INT,
    away_count          INT,
    -- 목표를 넘겨 더 한 순공 = max(순공 − 목표, 0). 폐관 수련만. DB가 계산해요
    overflow_seconds    INT GENERATED ALWAYS AS (
        CASE WHEN kind = 'SECLUSION' AND focus_seconds IS NOT NULL
             THEN GREATEST(focus_seconds - target_seconds, 0)
        END
    ) STORED,
    -- 집중률(%) = 순공 × 100 ÷ (순공 + 이탈 + 판정 불가), 내림. 일시정지는 분모에서 빼요. DB가 계산해요
    focus_rate          SMALLINT GENERATED ALWAYS AS (
        CASE WHEN focus_seconds + away_seconds + unknown_seconds > 0
             THEN (focus_seconds * 100 / (focus_seconds + away_seconds + unknown_seconds))::smallint
        END
    ) STORED,
    calc_version        SMALLINT,
    calculated_at       TIMESTAMPTZ,
    version             INT           NOT NULL DEFAULT 0,
    created_at          TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT pk_focus_sessions PRIMARY KEY (id),
    CONSTRAINT fk_focus_sessions_user    FOREIGN KEY (user_id)    REFERENCES users (id)    ON DELETE RESTRICT,
    CONSTRAINT fk_focus_sessions_subject FOREIGN KEY (subject_id) REFERENCES subjects (id) ON DELETE SET NULL,
    CONSTRAINT fk_focus_sessions_exam    FOREIGN KEY (exam_id)    REFERENCES exams (id)    ON DELETE RESTRICT,
    CONSTRAINT fk_focus_sessions_plan    FOREIGN KEY (plan_id)    REFERENCES plans (id)    ON DELETE RESTRICT,
    -- 입관 재시도 멱등 (같은 키면 같은 세션을 돌려줘요)
    CONSTRAINT uk_focus_sessions_client_key UNIQUE (user_id, client_key),
    -- 화면 번호 "제 37회 수련". 입관할 때 MAX(round_no) + 1
    CONSTRAINT uk_focus_sessions_round_no   UNIQUE (user_id, round_no),
    CONSTRAINT ck_focus_sessions_kind          CHECK (kind IN ('SECLUSION', 'BREATHING')),
    CONSTRAINT ck_focus_sessions_place_code    CHECK (place_code IN ('CAVE', 'CHAMBER', 'WATERFALL', 'PLUM', 'YARD', 'PAVILION')),
    CONSTRAINT ck_focus_sessions_current_state CHECK (current_state IN ('FOCUS', 'AWAY', 'UNKNOWN', 'PAUSED')),
    CONSTRAINT ck_focus_sessions_status        CHECK (status IN ('ACTIVE', 'ENDED', 'DISCARDED')),
    CONSTRAINT ck_focus_sessions_end_reason    CHECK (end_reason IN ('USER', 'PAUSE_TIMEOUT', 'CONNECTION_LOST')),
    CONSTRAINT ck_focus_sessions_platform      CHECK (client_platform IN ('PC_WEB', 'MOBILE_WEB')),
    -- 폐관 수련만 목표(1~180분)가 있어요
    CONSTRAINT ck_focus_sessions_target CHECK (
        (kind = 'SECLUSION' AND target_seconds BETWEEN 60 AND 10800)
        OR (kind = 'BREATHING' AND target_seconds IS NULL)
    ),
    CONSTRAINT ck_focus_sessions_active_not_ended CHECK ((status = 'ACTIVE') = (ended_at IS NULL)),
    CONSTRAINT ck_focus_sessions_ended_after_start CHECK (ended_at IS NULL OR ended_at >= started_at),
    -- 결과 없이 종료된 세션이 생기지 않게 해요
    CONSTRAINT ck_focus_sessions_ended_has_result CHECK (
        status <> 'ENDED'
        OR (focus_seconds IS NOT NULL AND calc_version IS NOT NULL AND end_reason IS NOT NULL)
    )
);
-- 사용자당 진행 중 세션 1개 (두 탭에서 동시에 입관해도 하나만 → 409 SESSION_ALREADY_ACTIVE)
CREATE UNIQUE INDEX uk_focus_sessions_one_active ON focus_sessions (user_id) WHERE status = 'ACTIVE';
-- 수련록 · 통계 · 기록 찾기
CREATE INDEX ix_focus_sessions_user_started ON focus_sessions (user_id, started_at DESC);
CREATE INDEX ix_focus_sessions_plan ON focus_sessions (plan_id);
CREATE INDEX ix_focus_sessions_subject ON focus_sessions (subject_id) WHERE subject_id IS NOT NULL;
-- 매분 정리 작업: 연결 끊김 1시간, 일시정지 1시간
CREATE INDEX ix_focus_sessions_active_last_seen ON focus_sessions (last_seen_at) WHERE status = 'ACTIVE';
CREATE INDEX ix_focus_sessions_active_paused ON focus_sessions (state_changed_at)
    WHERE status = 'ACTIVE' AND current_state = 'PAUSED';

-- plans ↔ focus_sessions 는 서로를 가리켜서, 두 테이블을 만든 뒤 FK를 걸어요.
-- (탈퇴 정리 때는 plans.pushed_by_session_id 를 먼저 비우고 지워야 해요. 둘 다 RESTRICT라서요)
ALTER TABLE plans
    ADD CONSTRAINT fk_plans_pushed_by_session
    FOREIGN KEY (pushed_by_session_id) REFERENCES focus_sessions (id) ON DELETE RESTRICT;


-- 수련 일지 (원본, 추가만). UPDATE·DELETE 하지 않아요
CREATE TABLE session_events (
    id           UUID         NOT NULL DEFAULT uuidv7(),
    session_id   UUID         NOT NULL,
    event_id     UUID         NOT NULL,
    seq          INT          NOT NULL,
    type         VARCHAR(20)  NOT NULL,
    source       VARCHAR(10)  NOT NULL,
    reason       VARCHAR(20),
    occurred_at  TIMESTAMPTZ  NOT NULL,   -- 프론트 시계 (계산 기준)
    payload      JSONB,                   -- AI 진단값만. 이미지·영상 금지
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),  -- 서버가 받은 시각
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
);
-- 계산은 (occurred_at, seq) 순
CREATE INDEX ix_session_events_timeline ON session_events (session_id, occurred_at, seq);


-- 계산된 구간 (원본 아님, 재계산할 때 세션 단위로 지우고 다시 만들어요)
CREATE TABLE focus_segments (
    id          UUID         NOT NULL DEFAULT uuidv7(),
    session_id  UUID         NOT NULL,
    seq         INT          NOT NULL,
    state       VARCHAR(10)  NOT NULL,
    reason      VARCHAR(20),
    started_at  TIMESTAMPTZ  NOT NULL,   -- 초 단위로 내림
    ended_at    TIMESTAMPTZ  NOT NULL,   -- 초 단위로 내림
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
);


-- =====================================================================
-- 4-5. 성장 (내공 · 경지)
-- =====================================================================

-- 사용자와 1:1. 내공은 원장 합계의 캐시예요 (다르면 원장이 맞아요)
CREATE TABLE user_growth (
    user_id      UUID         NOT NULL,
    inner_power  BIGINT       NOT NULL DEFAULT 0,
    realm_code   VARCHAR(20)  NOT NULL DEFAULT 'SAMRYU',
    version      INT          NOT NULL DEFAULT 0,
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT pk_user_growth PRIMARY KEY (user_id),
    CONSTRAINT fk_user_growth_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_user_growth_inner_power CHECK (inner_power >= 0),
    CONSTRAINT ck_user_growth_realm_code CHECK (realm_code IN (
        'SAMRYU', 'IRYU', 'ILRYU', 'JEOLJEONG', 'CHOJEOLJEONG', 'HWAGYEONG', 'HYEONGYEONG', 'SAENGSAGYEONG'
    ))
);


-- 출관 보상 판정. 세션당 1건 (중복 지급 방지 1차 방어선)
CREATE TABLE session_rewards (
    id            UUID          NOT NULL DEFAULT uuidv7(),
    session_id    UUID          NOT NULL,
    user_id       UUID          NOT NULL,
    status        VARCHAR(14)   NOT NULL,
    amount        INT           NOT NULL,
    base_minutes  INT           NOT NULL,
    multiplier    NUMERIC(3,2)  NOT NULL,
    goal_reached  BOOLEAN       NOT NULL DEFAULT false,
    penalized     BOOLEAN       NOT NULL DEFAULT false,
    reason_code   VARCHAR(30),
    rule_version  VARCHAR(20)   NOT NULL,
    calc_input    JSONB         NOT NULL,
    version       INT           NOT NULL DEFAULT 0,
    created_at    TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT pk_session_rewards PRIMARY KEY (id),
    CONSTRAINT fk_session_rewards_session FOREIGN KEY (session_id) REFERENCES focus_sessions (id) ON DELETE RESTRICT,
    CONSTRAINT fk_session_rewards_user    FOREIGN KEY (user_id)    REFERENCES users (id)          ON DELETE RESTRICT,
    CONSTRAINT uk_session_rewards_session UNIQUE (session_id),
    CONSTRAINT ck_session_rewards_status CHECK (status IN ('GRANTED', 'NOT_ELIGIBLE')),
    CONSTRAINT ck_session_rewards_reason_code CHECK (reason_code IN ('BELOW_MIN_FOCUS', 'SESSION_DISCARDED')),
    CONSTRAINT ck_session_rewards_amount CHECK (amount >= 0),
    -- 지급량이 0이면 GRANTED가 아니라 NOT_ELIGIBLE이에요
    CONSTRAINT ck_session_rewards_amount_status CHECK ((status = 'GRANTED') = (amount > 0))
);
-- 무인 성장 화면 "내공 획득 내역"
CREATE INDEX ix_session_rewards_user_created ON session_rewards (user_id, created_at DESC);


-- 내공 원장 (추가만). 사용자별 합계 = 정확한 내공. 틀린 지급은 음수 항목으로 바로잡아요
CREATE TABLE inner_power_ledger (
    id                 UUID          NOT NULL DEFAULT uuidv7(),
    user_id            UUID          NOT NULL,
    entry_type         VARCHAR(20)   NOT NULL,
    amount             INT           NOT NULL,
    session_reward_id  UUID          NOT NULL,
    memo               VARCHAR(200),
    created_at         TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT pk_inner_power_ledger PRIMARY KEY (id),
    CONSTRAINT fk_inner_power_ledger_user   FOREIGN KEY (user_id)           REFERENCES users (id)           ON DELETE RESTRICT,
    CONSTRAINT fk_inner_power_ledger_reward FOREIGN KEY (session_reward_id) REFERENCES session_rewards (id) ON DELETE RESTRICT,
    CONSTRAINT ck_inner_power_ledger_entry_type CHECK (entry_type IN ('SESSION_REWARD', 'REWARD_ADJUST')),
    CONSTRAINT ck_inner_power_ledger_amount CHECK (amount <> 0),
    -- 재판정 조정이면 사유가 꼭 있어요
    CONSTRAINT ck_inner_power_ledger_adjust_memo CHECK (entry_type <> 'REWARD_ADJUST' OR memo IS NOT NULL)
);
-- 이중 지급 2차 방어선: 판정 1건에 지급 항목은 1줄
CREATE UNIQUE INDEX uk_inner_power_ledger_reward_once ON inner_power_ledger (session_reward_id)
    WHERE entry_type = 'SESSION_REWARD';
CREATE INDEX ix_inner_power_ledger_user_created ON inner_power_ledger (user_id, created_at DESC);  -- 내 내역
CREATE INDEX ix_inner_power_ledger_created ON inner_power_ledger (created_at);                     -- 오늘·이번 달 랭킹


-- =====================================================================
-- 4-6. 문파 (합동 수련방)
-- =====================================================================

-- 그때그때 여는 방. 마지막 사람이 나가면 닫히고 다시 열지 않아요
CREATE TABLE study_rooms (
    id          UUID         NOT NULL DEFAULT uuidv7(),
    host_id     UUID         NOT NULL,
    name        VARCHAR(40)  NOT NULL,
    capacity    SMALLINT     NOT NULL DEFAULT 6,
    status      VARCHAR(10)  NOT NULL DEFAULT 'OPEN',
    closed_at   TIMESTAMPTZ,
    version     INT          NOT NULL DEFAULT 0,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT pk_study_rooms PRIMARY KEY (id),
    CONSTRAINT fk_study_rooms_host FOREIGN KEY (host_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT ck_study_rooms_capacity CHECK (capacity BETWEEN 2 AND 6),
    CONSTRAINT ck_study_rooms_status   CHECK (status IN ('OPEN', 'CLOSED')),
    CONSTRAINT ck_study_rooms_closed   CHECK ((status = 'CLOSED') = (closed_at IS NOT NULL))
);


-- 초대 코드 (재발급 이력 포함). 한 번 쓴 코드는 다시 쓰지 않아요
CREATE TABLE room_invites (
    id          UUID         NOT NULL DEFAULT uuidv7(),
    room_id     UUID         NOT NULL,
    code        CHAR(6)      NOT NULL,
    issued_by   UUID         NOT NULL,
    expires_at  TIMESTAMPTZ  NOT NULL,   -- 발급 + 24시간
    revoked_at  TIMESTAMPTZ,             -- 재발급하거나 방이 닫히면 채워요
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT pk_room_invites PRIMARY KEY (id),
    CONSTRAINT fk_room_invites_room   FOREIGN KEY (room_id)   REFERENCES study_rooms (id) ON DELETE RESTRICT,
    CONSTRAINT fk_room_invites_issuer FOREIGN KEY (issued_by) REFERENCES users (id)       ON DELETE RESTRICT,
    CONSTRAINT uk_room_invites_code UNIQUE (code),
    -- "HWZ-24X" → "HWZ24X" 로 정규화해서 저장 (프론트 invitationCode()와 같아요)
    CONSTRAINT ck_room_invites_code_format CHECK (code ~ '^[A-Z0-9]{6}$')
);
-- 방마다 살아 있는 코드는 1개
CREATE UNIQUE INDEX uk_room_invites_one_live ON room_invites (room_id) WHERE revoked_at IS NULL;


-- 방 입장 기록 (입장 1회 = 1행). 다시 들어오면 새 행이고 영상 공유 동의도 다시 받아요
CREATE TABLE room_participations (
    id                  UUID         NOT NULL DEFAULT uuidv7(),
    room_id             UUID         NOT NULL,
    user_id             UUID         NOT NULL,
    invite_id           UUID,         -- 방을 만든 사람은 NULL
    video_consented_at  TIMESTAMPTZ,
    joined_at           TIMESTAMPTZ  NOT NULL,
    left_at             TIMESTAMPTZ,  -- NULL이면 지금 방 안
    leave_reason        VARCHAR(16),
    CONSTRAINT pk_room_participations PRIMARY KEY (id),
    CONSTRAINT fk_room_participations_room   FOREIGN KEY (room_id)   REFERENCES study_rooms (id)  ON DELETE RESTRICT,
    CONSTRAINT fk_room_participations_user   FOREIGN KEY (user_id)   REFERENCES users (id)        ON DELETE RESTRICT,
    CONSTRAINT fk_room_participations_invite FOREIGN KEY (invite_id) REFERENCES room_invites (id) ON DELETE RESTRICT,
    CONSTRAINT ck_room_participations_leave_reason CHECK (leave_reason IN ('LEFT', 'DISCONNECTED', 'ROOM_CLOSED', 'WITHDRAWN')),
    CONSTRAINT ck_room_participations_left CHECK ((left_at IS NULL) = (leave_reason IS NULL))
);
-- 한 번에 한 방에만 있어요
CREATE UNIQUE INDEX uk_room_participations_one_room ON room_participations (user_id) WHERE left_at IS NULL;
-- 방 안 사람 수 (정원 검사)
CREATE INDEX ix_room_participations_room_present ON room_participations (room_id) WHERE left_at IS NULL;


-- 방 활동 (추가만). 매일 새벽 90일 지난 행을 지워요
CREATE TABLE room_activity_logs (
    id          UUID         NOT NULL DEFAULT uuidv7(),
    room_id     UUID         NOT NULL,
    user_id     UUID,         -- 시스템 이벤트면 NULL
    type        VARCHAR(20)  NOT NULL,
    payload     JSONB,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT pk_room_activity_logs PRIMARY KEY (id),
    CONSTRAINT fk_room_activity_logs_room FOREIGN KEY (room_id) REFERENCES study_rooms (id) ON DELETE RESTRICT,
    CONSTRAINT fk_room_activity_logs_user FOREIGN KEY (user_id) REFERENCES users (id)       ON DELETE RESTRICT,
    CONSTRAINT ck_room_activity_logs_type CHECK (type IN (
        'ROOM_CREATED', 'JOINED', 'LEFT', 'SHARE_ON', 'SHARE_OFF', 'INVITE_REISSUED',
        'HOST_CHANGED', 'ROOM_UPDATED', 'DISCONNECTED', 'RECONNECTED', 'ROOM_CLOSED'
    ))
);
CREATE INDEX ix_room_activity_logs_room_created ON room_activity_logs (room_id, created_at DESC);


-- =====================================================================
-- 테이블 설명 (DBeaver · IntelliJ 같은 DB 도구에 보여요)
-- =====================================================================
COMMENT ON TABLE users                 IS '서비스 사용자 (무호·문파·탈퇴 상태)';
COMMENT ON TABLE social_accounts       IS '로그인 수단. 소셜 계정 하나 = 계정 하나';
COMMENT ON TABLE user_terms_agreements IS '약관 동의 이력 (추가만)';
COMMENT ON TABLE user_settings         IS '사용자 설정 (1:1). 마지막 수련 환경';
COMMENT ON TABLE user_daily_goals      IS '하루 순공 목표 이력 (날짜별)';
COMMENT ON TABLE subjects              IS '과목 (하드 삭제)';
COMMENT ON TABLE exams                 IS '시험 · 비무 D-Day (soft delete)';
COMMENT ON TABLE exam_subjects         IS '시험 × 과목 연결';
COMMENT ON TABLE plan_series           IS '반복 계획 규칙';
COMMENT ON TABLE plans                 IS '수련 일정의 계획 한 칸';
COMMENT ON TABLE focus_sessions        IS '수련 한 회차 (폐관 수련 · 운기 조식)';
COMMENT ON TABLE session_events        IS '수련 일지 원본 (추가만)';
COMMENT ON TABLE focus_segments        IS '이벤트로 계산한 상태 구간 (다시 만들 수 있음)';
COMMENT ON TABLE user_growth           IS '내공 잔액 · 경지 (1:1, 원장 합계의 캐시)';
COMMENT ON TABLE session_rewards       IS '출관 보상 판정 (세션당 1건)';
COMMENT ON TABLE inner_power_ledger    IS '내공 원장 (추가만)';
COMMENT ON TABLE study_rooms           IS '합동 수련방';
COMMENT ON TABLE room_invites          IS '초대 코드 (재발급 이력 포함)';
COMMENT ON TABLE room_participations   IS '방 입장 기록 (입장 1회 = 1행)';
COMMENT ON TABLE room_activity_logs    IS '방 활동 로그 (90일 보관)';


-- =====================================================================
-- 로그인 세션 저장소 (Spring Session JDBC, ERD 8장 "로그인 유지")
-- spring.session.jdbc.initialize-schema 는 never 라서 이 마이그레이션이 테이블을 만들어요.
--
-- spring-session-jdbc 4.2.0 의 org/springframework/session/jdbc/schema-postgresql.sql 그대로예요.
-- ERD의 20개 테이블에는 세지 않아요. 만료 세션 정리는 Spring Session이 스스로 해요.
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
);

CREATE UNIQUE INDEX spring_session_ix1 ON spring_session (session_id);
CREATE INDEX spring_session_ix2 ON spring_session (expiry_time);
CREATE INDEX spring_session_ix3 ON spring_session (principal_name);

CREATE TABLE spring_session_attributes (
    session_primary_id  CHAR(36)      NOT NULL,
    attribute_name      VARCHAR(200)  NOT NULL,
    attribute_bytes     BYTEA         NOT NULL,
    CONSTRAINT spring_session_attributes_pk PRIMARY KEY (session_primary_id, attribute_name),
    CONSTRAINT spring_session_attributes_fk FOREIGN KEY (session_primary_id)
        REFERENCES spring_session (primary_id) ON DELETE CASCADE
);
