-- V5 추가 기능 스키마 초안 (ERD v0.7, 기능명세서 v1.2)
-- 국가자격 시험일정 · 24절기 수련 이벤트 · 퀘스트 · 화산파 랭킹 · 문파(그룹 스터디) · 학습 에이전트
--
-- 적용 방법: 백엔드에서 해당 기능을 구현할 때 backend/src/main/resources/db/migration/V5__additional_features.sql로 옮긴다.
-- 이 파일은 Flyway 경로 밖에 있어 자동 적용되지 않는다. V1~V4 적용 뒤 빈 MySQL 8.4에서 검증했다 (00-erd.md 16장).
-- 합동 수련방 API가 아직 없어 study_rooms·room_participations에 행이 없다는 전제다 (member_id NOT NULL 추가).

-- =====================================================================
-- 분류: 국가자격 시험일정 (공공데이터 캐시)
-- =====================================================================

-- 한국산업인력공단 국가자격 시험일정 응답 캐시, 사용자 소유가 아닌 공용 데이터
CREATE TABLE qualification_schedules (
    id               CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    jm_code          VARCHAR(10)  NOT NULL,   -- 공공데이터 종목 코드 (jmCd)
    jm_name          VARCHAR(60)  NOT NULL,   -- 정보처리기사
    exam_year        SMALLINT     NOT NULL,
    round_name       VARCHAR(40)  NOT NULL,   -- 2027년 정기 기사 1회
    exam_kind        VARCHAR(10)  NOT NULL,   -- WRITTEN(필기) / PRACTICAL(실기)
    apply_starts_on  DATE         NOT NULL,
    apply_ends_on    DATE         NOT NULL,
    exam_starts_on   DATE         NOT NULL,
    exam_ends_on     DATE         NOT NULL,
    result_on        DATE,
    fetched_at       DATETIME(6)  NOT NULL,   -- 공공데이터에서 받은 시각 (24시간 캐시 판단)
    created_at       DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at       DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_qualification_schedules PRIMARY KEY (id),
    CONSTRAINT uk_qualification_schedules_round UNIQUE (jm_code, exam_year, round_name, exam_kind),
    CONSTRAINT ck_qualification_schedules_kind CHECK (exam_kind IN ('WRITTEN', 'PRACTICAL')),
    CONSTRAINT ck_qualification_schedules_dates CHECK (
        apply_ends_on >= apply_starts_on AND exam_ends_on >= exam_starts_on
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin COMMENT='국가자격 시험일정 (공공데이터 캐시)';
CREATE INDEX ix_qualification_schedules_name_year ON qualification_schedules (jm_name, exam_year);

-- 공공데이터에서 추가한 시험이면 회차 연결, 같은 회차는 사용자당 1번 (지운 시험 제외)
ALTER TABLE exams
    ADD COLUMN qualification_schedule_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin AFTER exam_date,
    ADD COLUMN live_qualification_key VARCHAR(73) CHARACTER SET ascii COLLATE ascii_bin
        GENERATED ALWAYS AS (CASE WHEN deleted_at IS NULL AND qualification_schedule_id IS NOT NULL
                                  THEN CONCAT(user_id, ':', qualification_schedule_id) END) VIRTUAL,
    ADD CONSTRAINT fk_exams_qualification FOREIGN KEY (qualification_schedule_id)
        REFERENCES qualification_schedules (id) ON DELETE SET NULL;
CREATE UNIQUE INDEX uk_exams_live_qualification ON exams (live_qualification_key);


-- =====================================================================
-- 계획: 학습 에이전트 커리큘럼
-- =====================================================================

-- 학습 에이전트 질문 답변과 생성 결과 (최대 7일), 수련 일정에 담은 계획이 가리킴
CREATE TABLE study_curricula (
    id          CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    user_id     CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    field       VARCHAR(12)  NOT NULL,   -- CERTIFICATE / LANGUAGE / SELF_GROWTH / NCS
    target      VARCHAR(40)  NOT NULL,   -- 정보처리기사, 토익 ...
    job         VARCHAR(14)  NOT NULL,   -- STUDENT / JOB_SEEKER / EMPLOYEE / CAREER_CHANGE
    starts_on   DATE         NOT NULL,   -- 커리큘럼 시작일 (한국 날짜)
    slots       JSON         NOT NULL,   -- 칠한 칸 [{"weekday":1,"hour":20}, ...]
    result      JSON         NOT NULL,   -- {"sessions":[...],"materials":[...]}
    generator   VARCHAR(10)  NOT NULL,   -- LLM / RULE
    model       VARCHAR(40),             -- LLM 모델 이름
    applied_at  DATETIME(6),             -- 수련 일정에 담은 시각
    created_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_study_curricula PRIMARY KEY (id),
    CONSTRAINT fk_study_curricula_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT ck_study_curricula_field CHECK (field IN ('CERTIFICATE', 'LANGUAGE', 'SELF_GROWTH', 'NCS')),
    CONSTRAINT ck_study_curricula_job CHECK (job IN ('STUDENT', 'JOB_SEEKER', 'EMPLOYEE', 'CAREER_CHANGE')),
    CONSTRAINT ck_study_curricula_generator CHECK (
        (generator = 'LLM' AND model IS NOT NULL) OR (generator = 'RULE' AND model IS NULL)
    ),
    CONSTRAINT ck_study_curricula_slots CHECK (
        JSON_TYPE(slots) = 'ARRAY' AND JSON_LENGTH(slots) BETWEEN 1 AND 168
    ),
    CONSTRAINT ck_study_curricula_result CHECK (JSON_TYPE(result) = 'OBJECT')
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin COMMENT='학습 에이전트 주간 커리큘럼';
CREATE INDEX ix_study_curricula_user_created ON study_curricula (user_id, created_at DESC);

ALTER TABLE plans
    ADD COLUMN curriculum_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin AFTER series_id,
    ADD CONSTRAINT fk_plans_curriculum FOREIGN KEY (curriculum_id) REFERENCES study_curricula (id) ON DELETE SET NULL;


-- =====================================================================
-- 성장: 24절기 · 절기 보너스 · 퀘스트 보상 · 랭킹 스냅숏
-- =====================================================================

-- 한국천문연구원 특일 정보(24절기), 받기 전에는 계산값(CALC)
CREATE TABLE solar_terms (
    term_date   DATE         NOT NULL,   -- 한국 날짜
    term_code   VARCHAR(20)  NOT NULL,
    term_name   VARCHAR(4)   NOT NULL,   -- 대설
    source      VARCHAR(10)  NOT NULL,   -- KASI / CALC
    fetched_at  DATETIME(6)  NOT NULL,
    CONSTRAINT pk_solar_terms PRIMARY KEY (term_date),
    CONSTRAINT ck_solar_terms_source CHECK (source IN ('KASI', 'CALC')),
    CONSTRAINT ck_solar_terms_code CHECK (term_code IN (
        'IPCHUN', 'USU', 'GYEONGCHIP', 'CHUNBUN', 'CHEONGMYEONG', 'GOGU',
        'IPHA', 'SOMAN', 'MANGJONG', 'HAJI', 'SOSEO', 'DAESEO',
        'IPCHU', 'CHEOSEO', 'BAEKRO', 'CHUBUN', 'HALLO', 'SANGGANG',
        'IPDONG', 'SOSEOL', 'DAESEOL', 'DONGJI', 'SOHAN', 'DAEHAN'
    ))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin COMMENT='24절기 날짜';

-- 절기 날 보너스 (보상 규칙 v2): 최종 배율 multiplier에 이미 곱한 값, 사유 표시용으로 따로 남김
ALTER TABLE session_rewards
    ADD COLUMN event_code VARCHAR(20) AFTER penalized,
    ADD COLUMN event_multiplier NUMERIC(3,2) NOT NULL DEFAULT 1.00 AFTER event_code,
    ADD CONSTRAINT ck_session_rewards_event CHECK (
        (event_code IS NULL AND event_multiplier = 1.00) OR (event_code IS NOT NULL AND event_multiplier = 1.50)
    );

-- 퀘스트 보상 받기 (퀘스트·기간마다 1번), 진행도는 받을 때 계산한 값
CREATE TABLE quest_claims (
    id               CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    user_id          CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    period_type      VARCHAR(10)  NOT NULL,   -- DAILY / WEEKLY
    period_start     DATE         NOT NULL,   -- 한국 날짜, 주간은 월요일
    quest_code       VARCHAR(30)  NOT NULL,   -- d-retreat, w-focus-600 ...
    catalog_version  VARCHAR(10)  NOT NULL,
    reward           INT          NOT NULL,
    progress         JSON         NOT NULL,   -- {"metric":"todaySessions","current":1,"goal":1}
    claimed_at       DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_quest_claims PRIMARY KEY (id),
    CONSTRAINT fk_quest_claims_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT uk_quest_claims_once UNIQUE (user_id, period_type, period_start, quest_code),
    CONSTRAINT ck_quest_claims_period CHECK (period_type IN ('DAILY', 'WEEKLY')),
    CONSTRAINT ck_quest_claims_monday CHECK (period_type <> 'WEEKLY' OR WEEKDAY(period_start) = 0),
    CONSTRAINT ck_quest_claims_reward CHECK (reward > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin COMMENT='퀘스트 보상 받기';

-- 원장에 퀘스트 보상 추가: 항목마다 출처는 보상 판정 또는 퀘스트 받기 하나
ALTER TABLE inner_power_ledger
    DROP CHECK ck_inner_power_ledger_entry_type,
    MODIFY session_reward_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NULL,
    ADD COLUMN quest_claim_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin AFTER session_reward_id,
    ADD CONSTRAINT fk_inner_power_ledger_quest FOREIGN KEY (quest_claim_id) REFERENCES quest_claims (id) ON DELETE RESTRICT,
    ADD CONSTRAINT ck_inner_power_ledger_entry_type CHECK (entry_type IN ('SESSION_REWARD', 'REWARD_ADJUST', 'QUEST_REWARD')),
    ADD CONSTRAINT ck_inner_power_ledger_source CHECK (
        (entry_type IN ('SESSION_REWARD', 'REWARD_ADJUST') AND session_reward_id IS NOT NULL AND quest_claim_id IS NULL)
        OR (entry_type = 'QUEST_REWARD' AND quest_claim_id IS NOT NULL AND session_reward_id IS NULL AND amount > 0)
    );
-- 퀘스트 받기 1건에 원장 1줄
CREATE UNIQUE INDEX uk_inner_power_ledger_quest_once ON inner_power_ledger (quest_claim_id);

-- 화산파 랭킹 매시 스냅숏 (7일 보관), 화면은 가장 최근 스냅숏을 읽음
CREATE TABLE ranking_snapshots (
    id                  CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    captured_at         DATETIME(6)  NOT NULL,   -- 매시 정각 (UTC)
    period_type         VARCHAR(10)  NOT NULL,   -- TOTAL(누적) / WEEK(이번 주)
    period_start        DATE,                    -- WEEK: 그 주 월요일 (한국 날짜), TOTAL: NULL
    sect_code           VARCHAR(20)  NOT NULL,
    user_id             CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    ranking             INT          NOT NULL,   -- RANK() (같은 점수 같은 순위)
    score               BIGINT       NOT NULL,   -- 누적 내공 또는 이번 주 내공
    week_focus_seconds  INT          NOT NULL DEFAULT 0,
    CONSTRAINT pk_ranking_snapshots PRIMARY KEY (id),
    CONSTRAINT fk_ranking_snapshots_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT uk_ranking_snapshots_user UNIQUE (captured_at, period_type, user_id),
    CONSTRAINT ck_ranking_snapshots_period CHECK (period_type IN ('TOTAL', 'WEEK')),
    CONSTRAINT ck_ranking_snapshots_period_start CHECK ((period_type = 'WEEK') = (period_start IS NOT NULL)),
    CONSTRAINT ck_ranking_snapshots_values CHECK (ranking >= 1 AND score >= 0 AND week_focus_seconds >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin COMMENT='화산파 랭킹 매시 스냅숏';
CREATE INDEX ix_ranking_snapshots_board ON ranking_snapshots (sect_code, period_type, captured_at, ranking);
CREATE INDEX ix_ranking_snapshots_user ON ranking_snapshots (user_id, period_type, captured_at);


-- =====================================================================
-- 문파 (그룹 스터디): 계속 유지되는 방 · 멤버 · 공지
-- =====================================================================

ALTER TABLE study_rooms
    ADD COLUMN category VARCHAR(20) NOT NULL DEFAULT 'CERTIFICATE' AFTER name,
    ADD COLUMN goal_minutes SMALLINT NOT NULL DEFAULT 240 AFTER category,
    ADD COLUMN password_hash VARCHAR(100) AFTER capacity,   -- BCrypt, NULL이면 누구나 입장
    ADD COLUMN description VARCHAR(200) AFTER password_hash,
    ADD COLUMN nickname_rule VARCHAR(60) AFTER description,
    ALTER COLUMN capacity SET DEFAULT 12,
    DROP CHECK ck_study_rooms_capacity,
    ADD CONSTRAINT ck_study_rooms_capacity CHECK (capacity BETWEEN 2 AND 30),
    ADD CONSTRAINT ck_study_rooms_category CHECK (category IN (
        'CERTIFICATE', 'LANGUAGE', 'CIVIL_SERVICE', 'NCS_JOB', 'CODING', 'SELF_GROWTH'
    )),
    ADD CONSTRAINT ck_study_rooms_goal CHECK (goal_minutes BETWEEN 60 AND 960 AND goal_minutes % 60 = 0);
-- 문파 방 목록 (열린 방, 카테고리별 최신순)
CREATE INDEX ix_study_rooms_list ON study_rooms (status, category, created_at);

-- 방 멤버 (그만두기 전까지 유지), 방 안 닉네임·상태 메시지·자리 모습
CREATE TABLE room_members (
    id               CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    room_id          CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    user_id          CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    nickname         VARCHAR(12)  NOT NULL,
    nickname_lower   VARCHAR(12) GENERATED ALWAYS AS (LOWER(nickname)) VIRTUAL,
    status_message   VARCHAR(30),
    display_mode     VARCHAR(10)  NOT NULL DEFAULT 'PET',     -- CAMERA / PET
    pet_look         VARCHAR(10)  NOT NULL DEFAULT 'WHITE',   -- WHITE(백호) / GOLD(금호) / INK(묵호)
    joined_at        DATETIME(6)  NOT NULL,   -- 멤버가 된 시각
    last_entered_at  DATETIME(6)  NOT NULL,   -- 마지막 입장 (방장 미접속 위임 판단)
    left_at          DATETIME(6),             -- 그만둔 시각
    leave_reason     VARCHAR(16),             -- QUIT / WITHDRAWN / ROOM_CLOSED
    active_room_id   CHAR(36) CHARACTER SET ascii COLLATE ascii_bin
        GENERATED ALWAYS AS (CASE WHEN left_at IS NULL THEN room_id END) VIRTUAL,
    version          INT          NOT NULL DEFAULT 0,
    updated_at       DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_room_members PRIMARY KEY (id),
    CONSTRAINT fk_room_members_room FOREIGN KEY (room_id) REFERENCES study_rooms (id) ON DELETE RESTRICT,
    CONSTRAINT fk_room_members_user FOREIGN KEY (user_id) REFERENCES users (id)       ON DELETE RESTRICT,
    CONSTRAINT ck_room_members_nickname CHECK (CHAR_LENGTH(nickname) BETWEEN 2 AND 12),
    CONSTRAINT ck_room_members_display CHECK (display_mode IN ('CAMERA', 'PET')),
    CONSTRAINT ck_room_members_pet_look CHECK (pet_look IN ('WHITE', 'GOLD', 'INK')),
    CONSTRAINT ck_room_members_leave_reason CHECK (leave_reason IN ('QUIT', 'WITHDRAWN', 'ROOM_CLOSED')),
    CONSTRAINT ck_room_members_left CHECK ((left_at IS NULL) = (leave_reason IS NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin COMMENT='방 멤버 (그만두기 전까지 유지)';
-- 같은 방 안 닉네임은 대소문자 무시 1개, 한 사용자는 같은 방에 멤버 1명
CREATE UNIQUE INDEX uk_room_members_nickname ON room_members (active_room_id, nickname_lower);
CREATE UNIQUE INDEX uk_room_members_user ON room_members (active_room_id, user_id);
CREATE INDEX ix_room_members_user ON room_members (user_id, left_at);

-- 입장 기록은 멤버를 가리킴 (초대 코드 삭제)
ALTER TABLE room_participations
    DROP FOREIGN KEY fk_room_participations_invite,
    DROP COLUMN invite_id,
    ADD COLUMN member_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL AFTER user_id,
    ADD CONSTRAINT fk_room_participations_member FOREIGN KEY (member_id) REFERENCES room_members (id) ON DELETE RESTRICT,
    DROP CHECK ck_room_participations_leave_reason,
    ADD CONSTRAINT ck_room_participations_leave_reason CHECK (
        leave_reason IN ('LEFT', 'DISCONNECTED', 'ROOM_CLOSED', 'WITHDRAWN', 'QUIT')
    );

DROP TABLE room_invites;

-- 방장 공지 (숨김 삭제), 방을 만들 때 쓴 첫 공지는 고정
CREATE TABLE room_notices (
    id                CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    room_id           CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    author_member_id  CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    body              VARCHAR(300) NOT NULL,
    pinned            BOOLEAN      NOT NULL DEFAULT false,
    version           INT          NOT NULL DEFAULT 0,
    created_at        DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at        DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    deleted_at        DATETIME(6),
    CONSTRAINT pk_room_notices PRIMARY KEY (id),
    CONSTRAINT fk_room_notices_room   FOREIGN KEY (room_id)          REFERENCES study_rooms (id)  ON DELETE RESTRICT,
    CONSTRAINT fk_room_notices_author FOREIGN KEY (author_member_id) REFERENCES room_members (id) ON DELETE RESTRICT,
    CONSTRAINT ck_room_notices_body CHECK (CHAR_LENGTH(body) BETWEEN 1 AND 300),
    CONSTRAINT ck_room_notices_pinned_boolean CHECK (pinned IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin COMMENT='방 공지';
CREATE INDEX ix_room_notices_room ON room_notices (room_id, deleted_at, pinned, created_at DESC);

-- 공지 답변 (숨김 삭제)
CREATE TABLE room_notice_replies (
    id          CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    notice_id   CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    member_id   CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    body        VARCHAR(200) NOT NULL,
    created_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    deleted_at  DATETIME(6),
    CONSTRAINT pk_room_notice_replies PRIMARY KEY (id),
    CONSTRAINT fk_room_notice_replies_notice FOREIGN KEY (notice_id) REFERENCES room_notices (id)  ON DELETE RESTRICT,
    CONSTRAINT fk_room_notice_replies_member FOREIGN KEY (member_id) REFERENCES room_members (id) ON DELETE RESTRICT,
    CONSTRAINT ck_room_notice_replies_body CHECK (CHAR_LENGTH(body) BETWEEN 1 AND 200)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin COMMENT='공지 답변';
CREATE INDEX ix_room_notice_replies_notice ON room_notice_replies (notice_id, created_at);

-- 방 활동 종류: 코드 재발급 삭제, 멤버 가입·그만두기·공지 등록 추가
ALTER TABLE room_activity_logs
    DROP CHECK ck_room_activity_logs_type,
    ADD CONSTRAINT ck_room_activity_logs_type CHECK (type IN (
        'ROOM_CREATED', 'MEMBER_JOINED', 'MEMBER_QUIT', 'JOINED', 'LEFT', 'SHARE_ON', 'SHARE_OFF',
        'HOST_CHANGED', 'ROOM_UPDATED', 'NOTICE_POSTED', 'DISCONNECTED', 'RECONNECTED', 'ROOM_CLOSED'
    ));
