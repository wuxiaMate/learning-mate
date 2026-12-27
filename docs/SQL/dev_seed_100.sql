-- =====================================================================
-- LearningMate 로컬 개발 DB 리셋 + 사용자 100명 시드 (MySQL 8.4)
-- =====================================================================
-- 이 파일을 실행하면 모든 사용자 데이터를 지우고
-- 실행 시각 기준으로 "몇 주 동안 쓰던 서비스" 상태를 다시 만든다. 로컬 개발 DB 전용.
-- 사용자와 상관없는 데이터는 그대로 둔다: flyway_schema_history, shedlock, solar_terms,
-- 함께 보는 학습 자료(study_materials, study_methods, study_lectures)
--
-- 실행 (저장소 루트, PowerShell)
--   docker compose cp docs/SQL/dev_seed_100.sql mysql:/tmp/dev_seed_100.sql
--   docker compose exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql --default-character-set=utf8mb4 -u"$MYSQL_USER" "$MYSQL_DATABASE" < /tmp/dev_seed_100.sql'
--
-- 실행 후
--   - 로그인 세션도 지워지므로 브라우저에서 정문(/login)의 "테스트 계정 A/B로 입장"을 다시 누른다.
--   - 백엔드는 재시작하지 않아도 된다. 테스트 계정 입장은 무호로 사용자를 찾는다.
--   - 중간에 오류가 나면 DB가 빈 상태로 남을 수 있다. 원인을 고친 뒤 다시 실행하면 된다.
--
-- 만드는 데이터
--   - 테스트 계정 A: 8주차 사용자. 하루 2~3회 수련, 과목 5·시험 4·계획·반복 계획, 수련방 방장
--   - 테스트 계정 B: 가입 4일차. 기록 몇 건, 삼류, A의 수련방 멤버
--   - 무협풍 무호 98명: 활동량 5단계(최상위 4, 상위 8, 중상위 16, 중위 30, 입문 40)
--     약 20%는 최근 1주 이상 쉬어서 주간 랭킹에서 빠진다.
--   - admin (관리자, 랭킹 제외)
--   - 합동 수련방 10개 (멤버·공지·답글·입퇴장 기록), 7번 방 비밀번호 1234, 8번 방은 정원이 찬 방
--   - 지난 기간의 퀘스트 수령 기록 (오늘·이번 주 퀘스트는 비워 둬서 직접 받아 볼 수 있다)
--   - 화산파 랭킹 집계 2회 (3시간 전, 현재) → 순위 변동 표시
--
-- 보상·경지 계산은 SessionRewardPolicy, Realm, RankingDao.rankMembers 규칙을 따른다.
-- 같은 날 다시 실행하면 같은 분포가 다시 만들어진다(시각만 실행 시점 기준으로 이동).
-- =====================================================================

SET NAMES utf8mb4 COLLATE utf8mb4_0900_bin;
SET SESSION sql_safe_updates = 0;
SET SESSION cte_max_recursion_depth = 1000;

-- ---------------------------------------------------------------------
-- 0. 기준 시각 (DB 시각은 UTC, 날짜는 한국 날짜)
-- ---------------------------------------------------------------------
SET @now      = UTC_TIMESTAMP(6);
SET @today    = DATE(@now + INTERVAL 9 HOUR);
SET @week     = @today - INTERVAL WEEKDAY(@today) DAY;
SET @hour     = CAST(DATE_FORMAT(@now, '%Y-%m-%d %H:00:00') AS DATETIME);
SET @midnight = CAST(@today AS DATETIME) - INTERVAL 9 HOUR;   -- 오늘 0시(KST)의 UTC 시각

-- ---------------------------------------------------------------------
-- 1. 리셋
-- ---------------------------------------------------------------------
SET FOREIGN_KEY_CHECKS = 0;
TRUNCATE TABLE SPRING_SESSION_ATTRIBUTES;
TRUNCATE TABLE SPRING_SESSION;
TRUNCATE TABLE ranking_snapshots;
TRUNCATE TABLE ranking_snapshot_runs;
TRUNCATE TABLE room_activity_logs;
TRUNCATE TABLE room_notice_replies;
TRUNCATE TABLE room_notices;
TRUNCATE TABLE room_participations;
TRUNCATE TABLE room_members;
TRUNCATE TABLE study_rooms;
TRUNCATE TABLE inner_power_ledger;
TRUNCATE TABLE quest_claims;
TRUNCATE TABLE session_rewards;
TRUNCATE TABLE session_events;
TRUNCATE TABLE focus_segments;
TRUNCATE TABLE focus_sessions;
TRUNCATE TABLE study_completions;
TRUNCATE TABLE study_extras;
TRUNCATE TABLE study_plan_lectures;
TRUNCATE TABLE study_plan_revisions;
TRUNCATE TABLE study_plan_progress;
TRUNCATE TABLE study_curriculum_saves;
TRUNCATE TABLE plans;
TRUNCATE TABLE plan_series;
TRUNCATE TABLE calendar_events;
TRUNCATE TABLE calendar_event_series;
TRUNCATE TABLE exam_subjects;
TRUNCATE TABLE exams;
TRUNCATE TABLE subjects;
TRUNCATE TABLE user_growth;
TRUNCATE TABLE user_daily_goals;
TRUNCATE TABLE user_settings;
TRUNCATE TABLE user_terms_agreements;
TRUNCATE TABLE social_accounts;
TRUNCATE TABLE users;
SET FOREIGN_KEY_CHECKS = 1;

DROP TEMPORARY TABLE IF EXISTS seed_days, seed_users, seed_exams, seed_subjects, seed_sessions, seed_quests,
    seed_ledger, seed_ledger_cum, seed_rooms, seed_room_picks, seed_members, seed_visits, seed_notices;

START TRANSACTION;

-- ---------------------------------------------------------------------
-- 2. 사용자 설계표
--    joined_days: 며칠 전 가입, last_days: 마지막 수련이 며칠 전인지(0이면 최근까지 활동)
--    active_pct: 하루에 수련할 확률, daily_minutes: 수련한 날의 평균 순공(분)
-- ---------------------------------------------------------------------
CREATE TEMPORARY TABLE seed_days (d INT PRIMARY KEY);
INSERT INTO seed_days
WITH RECURSIVE r AS (SELECT 0 AS d UNION ALL SELECT d + 1 FROM r WHERE d < 420)
SELECT d FROM r;

CREATE TEMPORARY TABLE seed_users (
    slot          INT PRIMARY KEY,
    id            CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    nickname      VARCHAR(12) NOT NULL,
    role          VARCHAR(10) NOT NULL,
    tier          VARCHAR(10) NOT NULL,
    joined_days   INT NOT NULL,
    last_days     INT NOT NULL,
    active_pct    INT NOT NULL,
    daily_minutes INT NOT NULL,
    goal_minutes  INT NOT NULL,
    note_pct      INT NOT NULL,
    subj_count    INT NOT NULL,
    created_at    DATETIME(6) NOT NULL,
    INDEX (id)
);

INSERT INTO seed_users (slot, id, nickname, role, tier, joined_days, last_days, active_pct, daily_minutes,
                        goal_minutes, note_pct, subj_count, created_at)
VALUES
    (0, '0194d000-0000-7000-8000-000000000000', 'admin',         'ADMIN', 'ADMIN', 60, 0,  0,   0,  60,  0, 0, @midnight),
    (1, '0194d000-0000-7000-8000-000000000001', '테스트 계정 A', 'USER',  'A',     56, 0, 90, 250, 180, 40, 5, @midnight),
    (2, '0194d000-0000-7000-8000-000000000002', '테스트 계정 B', 'USER',  'B',      4, 0, 80,  40,  60, 30, 2, @midnight);

-- 나머지 98명: 접두 14개 × 접미 7개 = 98개의 서로 다른 무호
INSERT INTO seed_users (slot, id, nickname, role, tier, joined_days, last_days, active_pct, daily_minutes,
                        goal_minutes, note_pct, subj_count, created_at)
SELECT n, CONCAT('0194d000-0000-7000-8000-', LPAD(n, 12, '0')),
       CONCAT(ELT(1 + (n - 3) DIV 7, '청풍', '매화', '운해', '학산', '비천', '월하', '낙화',
                                     '소요', '백운', '은하', '철검', '무영', '청송', '홍염'),
              ELT(1 + (n - 3) % 7, '검객', '도사', '서생', '협객', '공자', '낭자', '거사')),
       'USER', tier, joined_days,
       IF((h DIV 7) % 100 < 20, LEAST(joined_days, 7 + (h DIV 11) % 24), LEAST(joined_days, (h DIV 13) % 3)),
       CASE tier WHEN 'LEGEND' THEN 88 WHEN 'EXPERT' THEN 80 WHEN 'ADVANCED' THEN 70 WHEN 'MIDDLE' THEN 60 ELSE 50 END,
       CASE tier WHEN 'LEGEND' THEN 240 + (h DIV 17) % 60 WHEN 'EXPERT' THEN 190 + (h DIV 17) % 60
                 WHEN 'ADVANCED' THEN 130 + (h DIV 17) % 40 WHEN 'MIDDLE' THEN 80 + (h DIV 17) % 40
                 ELSE 40 + (h DIV 17) % 30 END,
       60 + 30 * ((h DIV 19) % 7), 10, 2, @midnight
FROM (
    SELECT n, h, tier,
           CASE tier WHEN 'LEGEND' THEN 330 + h % 70 WHEN 'EXPERT' THEN 230 + h % 110
                     WHEN 'ADVANCED' THEN 90 + h % 90 WHEN 'MIDDLE' THEN 30 + h % 60 ELSE 3 + h % 37 END AS joined_days
    FROM (
        SELECT d + 3 AS n, CRC32(CONCAT('user:', d + 3)) AS h,
               CASE WHEN d + 3 <= 6 THEN 'LEGEND' WHEN d + 3 <= 14 THEN 'EXPERT' WHEN d + 3 <= 30 THEN 'ADVANCED'
                    WHEN d + 3 <= 60 THEN 'MIDDLE' ELSE 'NOVICE' END AS tier
        FROM seed_days WHERE d < 98
    ) base
) planned;

-- 가입 시각: 가입일 06:00(KST)
UPDATE seed_users SET created_at = CAST(@today AS DATETIME) - INTERVAL joined_days DAY - INTERVAL 3 HOUR;

SET @user_a = '0194d000-0000-7000-8000-000000000001';
SET @user_b = '0194d000-0000-7000-8000-000000000002';

-- ---------------------------------------------------------------------
-- 3. 계정 · 약관 · 설정 · 하루 목표
-- ---------------------------------------------------------------------
-- 직업: 테스트 계정 A 대학생, B 직장인, admin 기타, 나머지는 대학생·직장인·취준생이 많게 15개 값에 나눔
INSERT INTO users (id, nickname, sect_code, occupation, role, status, created_at, updated_at)
SELECT id, nickname, 'HWASAN',
       CASE slot WHEN 0 THEN 'OTHER' WHEN 1 THEN 'UNIVERSITY_STUDENT' WHEN 2 THEN 'EMPLOYEE'
            ELSE ELT(1 + CRC32(CONCAT('job:', slot)) % 24,
                     'UNIVERSITY_STUDENT', 'UNIVERSITY_STUDENT', 'UNIVERSITY_STUDENT', 'UNIVERSITY_STUDENT',
                     'EMPLOYEE', 'EMPLOYEE', 'EMPLOYEE', 'EMPLOYEE',
                     'JOB_SEEKER', 'JOB_SEEKER', 'JOB_SEEKER', 'JOB_SEEKER',
                     'SECONDARY_STUDENT', 'GRADUATE_STUDENT', 'EXAM_RETAKER', 'CIVIL_EXAM_PREP',
                     'CAREER_CHANGER', 'PUBLIC_OFFICIAL', 'PROFESSIONAL', 'SELF_EMPLOYED',
                     'FREELANCER', 'SOLDIER', 'HOMEMAKER', 'OTHER') END,
       role, 'ACTIVE', created_at, created_at FROM seed_users;

INSERT INTO user_terms_agreements (id, user_id, terms_type, terms_version, agreed, decided_at)
SELECT UUID(), u.id, t.terms_type, IF(t.terms_type IN ('SERVICE', 'PRIVACY'), '2026-12-24', '2026-12-07'),
       IF(t.terms_type = 'MARKETING', CRC32(CONCAT('mk:', u.slot)) % 100 < 40, TRUE), u.created_at
FROM seed_users u
CROSS JOIN (SELECT 'SERVICE' AS terms_type UNION ALL SELECT 'PRIVACY' UNION ALL SELECT 'AGE_14'
            UNION ALL SELECT 'MARKETING') t;

INSERT INTO user_settings (user_id, training_setup, version, updated_at)
SELECT id,
       CASE slot
           WHEN 1 THEN JSON_OBJECT('prepare', JSON_OBJECT('environment',
                           JSON_OBJECT('place', 'cave', 'sound', '빗소리', 'volume', 35)))
           WHEN 2 THEN JSON_OBJECT('prepare', JSON_OBJECT('environment',
                           JSON_OBJECT('place', 'waterfall', 'sound', '바람 소리', 'volume', 50)))
           ELSE JSON_OBJECT()
       END,
       0, created_at
FROM seed_users;

INSERT INTO user_daily_goals (id, user_id, goal_minutes, effective_from, created_at, updated_at)
SELECT UUID(), id, IF(slot = 1, 120, goal_minutes), DATE(created_at + INTERVAL 9 HOUR), created_at, created_at
FROM seed_users;

-- A는 3주 전에 하루 목표를 2시간 → 3시간으로 올렸다
INSERT INTO user_daily_goals (id, user_id, goal_minutes, effective_from, created_at, updated_at)
VALUES (UUID(), @user_a, 180, @today - INTERVAL 21 DAY,
        @midnight - INTERVAL 21 DAY, @midnight - INTERVAL 21 DAY);

-- ---------------------------------------------------------------------
-- 4. 시험 · 과목 (A·B는 직접 지정, 나머지는 과목 2개씩)
-- ---------------------------------------------------------------------
CREATE TEMPORARY TABLE seed_exams (
    user_id    CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    exam_no    INT NOT NULL,
    id         CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    name       VARCHAR(40) NOT NULL,
    days_until INT NOT NULL,
    PRIMARY KEY (user_id, exam_no)
);
INSERT INTO seed_exams VALUES
    (@user_a, 1, UUID(), '정보처리기사 필기', 24),
    (@user_a, 2, UUID(), 'SQLD',              10),
    (@user_a, 3, UUID(), 'TOEIC 정기시험',    45),
    (@user_a, 4, UUID(), '컴활 1급 필기',     -7),
    (@user_b, 1, UUID(), '코딩 테스트',       30);

INSERT INTO exams (id, user_id, name, exam_date, created_at, updated_at)
SELECT e.id, e.user_id, e.name, @today + INTERVAL e.days_until DAY,
       @midnight - INTERVAL IF(e.user_id = @user_a, 40, 3) DAY,
       @midnight - INTERVAL IF(e.user_id = @user_a, 40, 3) DAY
FROM seed_exams e;

CREATE TEMPORARY TABLE seed_subjects (
    user_id    CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    subject_no INT NOT NULL,
    id         CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    name       VARCHAR(40) NOT NULL,
    color_key  VARCHAR(10) NOT NULL,
    exam_no    INT,
    exam_id    CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    PRIMARY KEY (user_id, subject_no)
);
INSERT INTO seed_subjects (user_id, subject_no, id, name, color_key, exam_no) VALUES
    (@user_a, 1, UUID(), '데이터베이스',    'PINE',    2),
    (@user_a, 2, UUID(), '소프트웨어 설계', 'CRIMSON', 1),
    (@user_a, 3, UUID(), '운영체제',        'INK',     1),
    (@user_a, 4, UUID(), '영어 독해',       'SAND',    3),
    (@user_a, 5, UUID(), '스프레드시트',    'PINE',    4),
    (@user_b, 1, UUID(), '알고리즘',        'CRIMSON', 1),
    (@user_b, 2, UUID(), '자료구조',        'INK',     1);

-- 나머지 사용자: 과목 목록 12개에서 서로 다른 2개
INSERT INTO seed_subjects (user_id, subject_no, id, name, color_key, exam_no)
SELECT u.id, k.no, UUID(),
       ELT(1 + IF(k.no = 1, u.h % 12, (u.h % 12 + 1 + (u.h DIV 12) % 11) % 12),
           '정보처리기사', 'SQLD', '토익', '한국사', '컴활 1급', '행정법',
           '공무원 국어', '알고리즘', '영어 회화', 'JLPT N2', '전기기사', '재무회계'),
       ELT(1 + (u.h + k.no) % 4, 'PINE', 'CRIMSON', 'SAND', 'INK'), NULL
FROM (SELECT id, CRC32(CONCAT('subj:', slot)) AS h FROM seed_users WHERE slot >= 3) u
CROSS JOIN (SELECT 1 AS no UNION ALL SELECT 2) k;

UPDATE seed_subjects s JOIN seed_exams e ON e.user_id = s.user_id AND e.exam_no = s.exam_no
SET s.exam_id = e.id;

INSERT INTO subjects (id, user_id, name, color_key, sort_order, created_at, updated_at)
SELECT s.id, s.user_id, s.name, s.color_key, s.subject_no - 1, u.created_at, u.created_at
FROM seed_subjects s JOIN seed_users u ON u.id = s.user_id;

INSERT INTO exam_subjects (exam_id, subject_id, created_at)
SELECT exam_id, id, @midnight - INTERVAL 3 DAY FROM seed_subjects WHERE exam_id IS NOT NULL;

-- ---------------------------------------------------------------------
-- 5. 계획 (A: 최근 6일~앞으로 13일 하루 2칸 + 화·목 반복 계획, B: 앞으로 2칸)
-- ---------------------------------------------------------------------
INSERT INTO plans (id, user_id, subject_id, exam_id, title, color_key, starts_at, ends_at, target_minutes,
                   created_at, updated_at)
SELECT UUID(), @user_a, s.id, s.exam_id,
       -- day_no는 음수(지난 날)가 있어 나머지 연산은 0 이상인 day_index로 계산
       CONCAT(s.name, ' · ', ELT(1 + (p.day_index + p.block_no) % 4, '개념 정리', '기출 풀이', '오답 복습', '요약 노트')),
       ELT(1 + (p.day_index * 2 + p.block_no) % 8, 'BLUE', 'GREEN', 'PURPLE', 'NAVY', 'ORANGE', 'RED', 'YELLOW', 'BLACK'),
       @midnight + INTERVAL p.day_no DAY + INTERVAL p.local_minute MINUTE,
       @midnight + INTERVAL p.day_no DAY + INTERVAL (p.local_minute + p.duration) MINUTE,
       p.target, @midnight - INTERVAL 7 DAY, @midnight - INTERVAL 7 DAY
FROM (
    SELECT d.d AS day_index, d.d - 6 AS day_no, b.block_no, b.local_minute, b.duration, b.target
    FROM seed_days d
    CROSS JOIN (SELECT 0 AS block_no, 540 AS local_minute, 90 AS duration, 60 AS target
                UNION ALL SELECT 1, 930, 60, 45) b
    WHERE d.d <= 19
) p
JOIN (SELECT * FROM seed_subjects WHERE user_id = @user_a) s
  ON s.subject_no = 1 + (p.day_index + p.block_no) % 5;

SET @series_a = '0194d000-0000-7000-8002-000000000001';
INSERT INTO plan_series (id, user_id, title, subject_id, exam_id, color_key, start_minute, duration_minutes,
                         target_minutes, repeat_type, weekdays, starts_on, ends_on, created_at, updated_at)
SELECT @series_a, @user_a, '오답 노트 정리', id, exam_id, 'PURPLE', 1200, 90, 60, 'WEEKLY', JSON_ARRAY(2, 4),
       @today - INTERVAL 14 DAY, @today + INTERVAL 28 DAY, @midnight - INTERVAL 15 DAY, @midnight - INTERVAL 15 DAY
FROM seed_subjects WHERE user_id = @user_a AND subject_no = 1;

INSERT INTO plans (id, user_id, series_id, occurrence_date, subject_id, exam_id, title, color_key, starts_at, ends_at,
                   target_minutes, created_at, updated_at)
SELECT UUID(), @user_a, @series_a, day, ps.subject_id, ps.exam_id, ps.title, ps.color_key,
       CAST(day AS DATETIME) - INTERVAL 9 HOUR + INTERVAL 1200 MINUTE,
       CAST(day AS DATETIME) - INTERVAL 9 HOUR + INTERVAL 1290 MINUTE,
       60, ps.created_at, ps.created_at
FROM (SELECT @today - INTERVAL 14 DAY + INTERVAL d DAY AS day FROM seed_days WHERE d <= 42) days
JOIN plan_series ps ON ps.id = @series_a
WHERE WEEKDAY(day) IN (1, 3);

INSERT INTO plans (id, user_id, subject_id, exam_id, title, color_key, starts_at, ends_at, target_minutes,
                   created_at, updated_at)
SELECT UUID(), @user_b, s.id, s.exam_id, CONCAT(s.name, ' 문제 풀이'), IF(s.subject_no = 1, 'GREEN', 'BLUE'),
       @midnight + INTERVAL s.subject_no DAY + INTERVAL 19 HOUR,
       @midnight + INTERVAL s.subject_no DAY + INTERVAL 20 HOUR,
       40, @midnight - INTERVAL 1 DAY, @midnight - INTERVAL 1 DAY
FROM seed_subjects s WHERE s.user_id = @user_b;

-- ---------------------------------------------------------------------
-- 6. 수련 기록 설계 (하루 최대 3회: 아침 07~09시, 오후 13~15시, 저녁 19:30~21시 시작)
--    폐관 수련 88%, 운기 조식 12%. 이탈 없음 50%, 짧은 이탈 40%, 긴 이탈(집중률 70% 미만) 10%
-- ---------------------------------------------------------------------
CREATE TEMPORARY TABLE seed_sessions AS
SELECT y.*,
       ROW_NUMBER() OVER (PARTITION BY y.user_id ORDER BY y.started_at) AS round_no,
       UUID() AS session_id,
       UUID() AS reward_id
FROM (
    SELECT x.*,
           x.started_at + INTERVAL (x.focus_sec + x.away_sec) SECOND AS ended_at,
           x.started_at + INTERVAL x.f1_sec SECOND AS away_at,
           x.started_at + INTERVAL (x.f1_sec + x.away_sec) SECOND AS back_at,
           (x.focus_sec * 100) DIV (x.focus_sec + x.away_sec) AS focus_rate
    FROM (
        SELECT w.*,
               CAST(@today AS DATETIME) - INTERVAL w.d DAY + INTERVAL (w.start_min - 540) MINUTE
                 + INTERVAL ((w.h DIV 37) % 60) SECOND AS started_at,
               w.focus_min * 60 + (w.h DIV 29) % 60 AS focus_sec,
               w.away_min * 60 AS away_sec,
               IF(w.away_min > 0, (w.focus_min * 60 * (30 + (w.h DIV 41) % 40)) DIV 100,
                  w.focus_min * 60 + (w.h DIV 29) % 60) AS f1_sec
        FROM (
            SELECT v.*,
                   CASE WHEN v.kind = 'BREATHING' THEN 0
                        WHEN (v.h DIV 17) % 100 < 50 THEN 0
                        WHEN (v.h DIV 17) % 100 < 90 THEN 1 + (v.h DIV 19) % GREATEST(1, v.focus_min DIV 6)
                        ELSE CEIL(v.focus_min * (45 + (v.h DIV 23) % 30) / 100)
                   END AS away_min,
                   IF(v.kind = 'SECLUSION',
                      LEAST(180, GREATEST(10, ROUND(v.focus_min * (70 + (v.h DIV 13) % 46) / 500) * 5)),
                      NULL) AS target_min
            FROM (
                SELECT c.*,
                       IF((c.h DIV 7) % 100 < 12, 'BREATHING', 'SECLUSION') AS kind,
                       IF((c.h DIV 7) % 100 < 12, 10 + (c.h DIV 11) % 21,
                          LEAST(150, GREATEST(10, ROUND(c.daily_minutes / c.est_n * (75 + c.h % 51) / 100)))) AS focus_min,
                       CASE c.idx WHEN 1 THEN 420 + (c.h DIV 31) % 120
                                  WHEN 2 THEN 780 + (c.h DIV 31) % 120
                                  ELSE 1170 + (c.h DIV 31) % 90 END AS start_min
                FROM (
                    SELECT u.slot, u.id AS user_id, u.subj_count, u.note_pct, u.created_at AS user_created_at,
                           u.daily_minutes,
                           1 + LEAST(90, u.daily_minutes DIV 2) / 100 + LEAST(70, u.daily_minutes DIV 4) / 100 AS est_n,
                           -- CRC32는 UNSIGNED라 음수가 나오는 시각 계산을 위해 SIGNED로 변환
                           d.d, i.idx, CAST(CRC32(CONCAT_WS(':', 's', u.slot, d.d, i.idx)) AS SIGNED) AS h
                    FROM seed_users u
                    JOIN seed_days d ON d.d BETWEEN u.last_days AND u.joined_days
                    JOIN (SELECT 1 AS idx UNION ALL SELECT 2 UNION ALL SELECT 3) i
                    WHERE u.role = 'USER'
                      AND CRC32(CONCAT_WS(':', 'a', u.slot, d.d)) % 100 < u.active_pct
                      AND i.idx <= 1 + (CRC32(CONCAT_WS(':', 'b', u.slot, d.d)) % 100 < LEAST(90, u.daily_minutes DIV 2))
                                     + (CRC32(CONCAT_WS(':', 'c', u.slot, d.d)) % 100 < LEAST(70, u.daily_minutes DIV 4))
                ) c
            ) v
        ) w
    ) x
) y
WHERE y.ended_at <= @now - INTERVAL 1 MINUTE
  AND y.started_at > y.user_created_at;

ALTER TABLE seed_sessions
    ADD COLUMN multiplier   DECIMAL(3,2),
    ADD COLUMN amount       INT,
    ADD COLUMN goal_reached TINYINT,
    ADD COLUMN penalized    TINYINT,
    ADD COLUMN place_code   VARCHAR(20),
    ADD COLUMN title        VARCHAR(100),
    ADD COLUMN note         VARCHAR(100),
    ADD COLUMN subject_id   CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    ADD COLUMN exam_id      CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    ADD COLUMN promoted     VARCHAR(20),
    ADD INDEX ix_seed_sessions_user (user_id),
    ADD INDEX ix_seed_sessions_reward (reward_id);

-- 보상: SessionRewardPolicy와 동일 (분 절사, 집중률 70% 미만 0.5배, 목표 달성 1.2배, 운기 조식 1.0배)
UPDATE seed_sessions SET
    goal_reached = (kind = 'SECLUSION' AND focus_sec >= target_min * 60),
    penalized    = (kind = 'SECLUSION' AND focus_rate < 70),
    multiplier   = CASE WHEN kind = 'BREATHING' THEN 1.00 WHEN focus_rate < 70 THEN 0.50
                        WHEN focus_sec >= target_min * 60 THEN 1.20 ELSE 1.00 END,
    place_code   = IF(kind = 'BREATHING', ELT(1 + h % 3, 'PLUM', 'YARD', 'PAVILION'),
                      ELT(1 + h % 3, 'CAVE', 'CHAMBER', 'WATERFALL')),
    title        = '운기 조식',
    note         = IF(CRC32(CONCAT('note:', slot, ':', d, ':', idx)) % 100 < note_pct,
                      ELT(1 + (h DIV 43) % 10, '오늘은 집중이 잘 됐다.', '기출 한 회차 끝.', '오답 정리 필요',
                          '졸려서 중간에 쉬었다.', '개념이 정리되는 느낌', '내일은 더 일찍 시작하기',
                          '모의고사 점수 올랐다!', '암기 위주로 복습', '문제 풀이 속도가 붙었다.',
                          '휴대폰 멀리 두니 확실히 낫다.'),
                      NULL);
UPDATE seed_sessions SET amount = FLOOR((focus_sec DIV 60) * multiplier);

UPDATE seed_sessions s
JOIN seed_subjects ss ON ss.user_id = s.user_id AND ss.subject_no = 1 + s.h % s.subj_count
SET s.subject_id = ss.id, s.exam_id = ss.exam_id, s.title = ss.name
WHERE s.kind = 'SECLUSION';

-- ---------------------------------------------------------------------
-- 7. 지난 기간의 퀘스트 수령 (오늘·이번 주는 비움)
-- ---------------------------------------------------------------------
CREATE TEMPORARY TABLE seed_quests AS
SELECT UUID() AS id, q.* FROM (
    SELECT user_id, CAST('DAILY' AS CHAR(10)) AS period_type, @today - INTERVAL d DAY AS period_start,
           CAST('d-retreat' AS CHAR(30)) AS quest_code, 20 AS reward, CAST('todaySessions' AS CHAR(30)) AS metric, 1 AS goal,
           COUNT(*) AS current_value, MIN(ended_at) + INTERVAL 3 MINUTE AS claimed_at
    FROM seed_sessions
    WHERE kind = 'SECLUSION' AND d >= 1 AND idx IN (1, 2)
    GROUP BY user_id, d
    HAVING CRC32(CONCAT('qd:', CONVERT(user_id USING utf8mb4), ':', d)) % 100 < 55
) q;

INSERT INTO seed_quests (id, user_id, period_type, period_start, quest_code, reward, metric, goal, current_value, claimed_at)
SELECT UUID(), user_id, 'WEEKLY', week_start, 'w-focus-300', 60, 'weekMinutes', 300, SUM(focus_sec) DIV 60,
       LEAST(MAX(ended_at) + INTERVAL 5 MINUTE,
             CAST(week_start + INTERVAL 7 DAY AS DATETIME) - INTERVAL 9 HOUR - INTERVAL 1 SECOND)
FROM (SELECT user_id, focus_sec, ended_at,
             (@today - INTERVAL d DAY) - INTERVAL WEEKDAY(@today - INTERVAL d DAY) DAY AS week_start
      FROM seed_sessions) s
WHERE week_start < @week
GROUP BY user_id, week_start
HAVING SUM(focus_sec) >= 300 * 60 AND CRC32(CONCAT('qw:', CONVERT(user_id USING utf8mb4), ':', week_start)) % 100 < 60;

-- ---------------------------------------------------------------------
-- 8. 내공 원장 순서대로 누적해 경지 상승 시점 표시
-- ---------------------------------------------------------------------
CREATE TEMPORARY TABLE seed_ledger AS
SELECT user_id, CAST('SESSION_REWARD' AS CHAR(20)) AS entry_type, amount, reward_id AS ref_id, ended_at AS created_at
FROM seed_sessions WHERE amount > 0;

INSERT INTO seed_ledger (user_id, entry_type, amount, ref_id, created_at)
SELECT user_id, 'QUEST_REWARD', reward, id, claimed_at FROM seed_quests;

CREATE TEMPORARY TABLE seed_ledger_cum AS
SELECT l.*, SUM(l.amount) OVER (PARTITION BY l.user_id ORDER BY l.created_at, l.ref_id) AS cum
FROM seed_ledger l;
ALTER TABLE seed_ledger_cum ADD INDEX ix_seed_ledger_cum_ref (ref_id);

-- 경지 단계 = 넘은 임계값 수 (Realm: 1천·3천·8천·1만5천·3만·5만·8만)
UPDATE seed_sessions s JOIN seed_ledger_cum c ON c.ref_id = s.reward_id
SET s.promoted = IF(
    (c.cum >= 1000) + (c.cum >= 3000) + (c.cum >= 8000) + (c.cum >= 15000) + (c.cum >= 30000) + (c.cum >= 50000) + (c.cum >= 80000)
  > (c.cum - c.amount >= 1000) + (c.cum - c.amount >= 3000) + (c.cum - c.amount >= 8000) + (c.cum - c.amount >= 15000)
    + (c.cum - c.amount >= 30000) + (c.cum - c.amount >= 50000) + (c.cum - c.amount >= 80000),
    ELT(1 + (c.cum >= 1000) + (c.cum >= 3000) + (c.cum >= 8000) + (c.cum >= 15000) + (c.cum >= 30000)
          + (c.cum >= 50000) + (c.cum >= 80000),
        'SAMRYU', 'IRYU', 'ILRYU', 'JEOLJEONG', 'CHOJEOLJEONG', 'HWAGYEONG', 'HYEONGYEONG', 'SAENGSAGYEONG'),
    NULL);

-- ---------------------------------------------------------------------
-- 9. 수련 기록 저장 (세션 · 일지 · 구간 · 보상 · 퀘스트 · 원장 · 성장)
-- ---------------------------------------------------------------------
INSERT INTO focus_sessions (
    id, user_id, round_no, client_key, kind, title, subject_id, exam_id, target_seconds, place_code,
    current_state, state_changed_at, status, end_reason, client_platform, client_device_id, started_at,
    ended_at, last_seen_at, focus_seconds, away_seconds, unknown_seconds, paused_seconds, away_count,
    calc_version, calculated_at, note, created_at, updated_at
)
SELECT session_id, user_id, round_no, UUID(), kind, title, subject_id, exam_id, target_min * 60, place_code,
       'FOCUS', IF(away_sec > 0, back_at, started_at), 'ENDED', 'USER',
       IF(h % 4 = 0, 'MOBILE_WEB', 'PC_WEB'), 'dev-seed-100', started_at,
       ended_at, ended_at, focus_sec, away_sec, 0, 0, IF(away_sec > 0, 1, 0),
       1, ended_at, note, started_at, ended_at
FROM seed_sessions;

-- 수련 일지: 입관 → (이탈 → 복귀) → 출관
INSERT INTO session_events (id, session_id, event_id, seq, type, source, reason, occurred_at, created_at)
SELECT UUID(), s.session_id, UUID(),
       IF(e.step = 4 AND s.away_sec = 0, 2, e.step),
       ELT(e.step, 'START', 'AWAY', 'FOCUS', 'END'),
       IF(e.step IN (2, 3), 'AI', 'USER'),
       IF(e.step = 2, 'OTHER', NULL),
       ELT(e.step, s.started_at, s.away_at, s.back_at, s.ended_at),
       ELT(e.step, s.started_at, s.away_at, s.back_at, s.ended_at)
FROM seed_sessions s
CROSS JOIN (SELECT 1 AS step UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4) e
WHERE e.step IN (1, 4) OR s.away_sec > 0;

INSERT INTO focus_segments (id, session_id, seq, state, reason, started_at, ended_at, seconds)
SELECT UUID(), s.session_id, g.seq,
       IF(g.seq = 2, 'AWAY', 'FOCUS'),
       IF(g.seq = 2, 'OTHER', NULL),
       ELT(g.seq, s.started_at, s.away_at, s.back_at),
       IF(s.away_sec = 0, s.ended_at, ELT(g.seq, s.away_at, s.back_at, s.ended_at)),
       IF(s.away_sec = 0, s.focus_sec, ELT(g.seq, s.f1_sec, s.away_sec, s.focus_sec - s.f1_sec))
FROM seed_sessions s
CROSS JOIN (SELECT 1 AS seq UNION ALL SELECT 2 UNION ALL SELECT 3) g
WHERE g.seq = 1 OR s.away_sec > 0;

INSERT INTO session_rewards (id, session_id, user_id, status, amount, base_minutes, multiplier, goal_reached,
                             penalized, reason_code, rule_version, calc_input, promoted_to_realm, created_at, updated_at)
SELECT reward_id, session_id, user_id, IF(amount > 0, 'GRANTED', 'NOT_ELIGIBLE'), amount, focus_sec DIV 60,
       multiplier, goal_reached, penalized, IF(amount > 0, NULL, 'BELOW_MIN_REWARD'), 'v1',
       JSON_OBJECT('kind', kind, 'focusSeconds', focus_sec, 'targetSeconds', target_min * 60,
                   'focusRate', focus_rate, 'calcVersion', 1),
       promoted, ended_at, ended_at
FROM seed_sessions;

INSERT INTO quest_claims (id, user_id, period_type, period_start, quest_code, catalog_version, reward, progress, claimed_at)
SELECT id, user_id, period_type, period_start, quest_code, 'v1', reward,
       JSON_OBJECT('metric', metric, 'goal', goal, 'current', current_value), claimed_at
FROM seed_quests;

INSERT INTO inner_power_ledger (id, user_id, entry_type, amount, session_reward_id, quest_claim_id, created_at)
SELECT UUID(), user_id, entry_type, amount,
       IF(entry_type = 'SESSION_REWARD', ref_id, NULL), IF(entry_type = 'QUEST_REWARD', ref_id, NULL), created_at
FROM seed_ledger;

INSERT INTO user_growth (user_id, inner_power, realm_code, version, updated_at)
SELECT u.id, COALESCE(l.power, 0),
       ELT(1 + (COALESCE(l.power, 0) >= 1000) + (COALESCE(l.power, 0) >= 3000) + (COALESCE(l.power, 0) >= 8000)
             + (COALESCE(l.power, 0) >= 15000) + (COALESCE(l.power, 0) >= 30000) + (COALESCE(l.power, 0) >= 50000)
             + (COALESCE(l.power, 0) >= 80000),
           'SAMRYU', 'IRYU', 'ILRYU', 'JEOLJEONG', 'CHOJEOLJEONG', 'HWAGYEONG', 'HYEONGYEONG', 'SAENGSAGYEONG'),
       0, @now
FROM seed_users u
LEFT JOIN (SELECT user_id, SUM(amount) AS power FROM seed_ledger GROUP BY user_id) l ON l.user_id = u.id;

-- A의 최근 아침 수련은 그날 09:00 계획과 연결
UPDATE focus_sessions s
JOIN plans p ON p.user_id = s.user_id AND p.series_id IS NULL AND p.deleted_at IS NULL
            AND DATE(p.starts_at + INTERVAL 9 HOUR) = DATE(s.started_at + INTERVAL 9 HOUR)
            AND TIME(p.starts_at + INTERVAL 9 HOUR) = '09:00:00'
SET s.plan_id = p.id
WHERE s.user_id = @user_a AND s.kind = 'SECLUSION' AND TIME(s.started_at + INTERVAL 9 HOUR) < '10:00:00';

-- ---------------------------------------------------------------------
-- 10. 합동 수련방 (7번 방 비밀번호 1234, 8번 방은 정원 6명이 다 찬 방)
-- ---------------------------------------------------------------------
CREATE TEMPORARY TABLE seed_rooms (
    no            INT PRIMARY KEY,
    id            CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    name          VARCHAR(40) NOT NULL,
    category      VARCHAR(20) NOT NULL,
    goal_minutes  INT NOT NULL,
    capacity      INT NOT NULL,
    host_slot     INT NOT NULL,
    member_target INT NOT NULL,
    password_hash VARCHAR(100),
    description   VARCHAR(200),
    created_days  INT NOT NULL
);
INSERT INTO seed_rooms VALUES
    (1,  '0194d000-0000-7000-8001-000000000001', '화산 새벽 수련',       'CERTIFICATE',   240, 12,  1,  8, NULL,
         '정보처리기사·SQLD 함께 준비해요. 아침 7시 전 입관 환영', 30),
    (2,  '0194d000-0000-7000-8001-000000000002', '매화검수 토익반',      'LANGUAGE',      180, 10,  3,  7, NULL,
         '하루 LC 1세트, RC 1세트. 점수 인증은 공지 답글로', 45),
    (3,  '0194d000-0000-7000-8001-000000000003', '공시 9급 행정학',      'CIVIL_SERVICE', 480, 20,  7, 14, NULL,
         '하루 8시간 순공 목표. 휴대폰은 멀리', 50),
    (4,  '0194d000-0000-7000-8001-000000000004', 'NCS 모의고사 스터디',  'NCS_JOB',       240,  8, 15,  6, NULL,
         '주 2회 모의고사, 나머지는 각자 약점 보완', 28),
    (5,  '0194d000-0000-7000-8001-000000000005', '코딩테스트 매일 한 문제', 'CODING',     120,  6, 20,  4, NULL,
         '백준·프로그래머스 하루 한 문제 이상', 35),
    (6,  '0194d000-0000-7000-8001-000000000006', '독서와 자기계발',      'SELF_GROWTH',    60, 12, 35,  5, NULL,
         '하루 한 시간, 읽은 내용을 한 줄로 남겨요', 25),
    (7,  '0194d000-0000-7000-8001-000000000007', '야간 몰입반',          'CERTIFICATE',   300, 15,  4,  9,
         '$2a$10$bM5p5udJGOONkOLEHcLEUOPnFs.epHYXiSbjwsFPC9FIYO3G9.nPm',
         '밤 9시 이후 집중하는 사람들. 비밀번호는 방장에게', 40),
    (8,  '0194d000-0000-7000-8001-000000000008', 'JLPT N2 합격반',       'LANGUAGE',      180,  6, 41,  6, NULL,
         '정원이 찼어요. 자리가 나면 공지로 알려요', 20),
    (9,  '0194d000-0000-7000-8001-000000000009', '전기기사 실기 준비',   'CERTIFICATE',   360, 10,  9,  6, NULL,
         '실기 기출 회독 같이 해요', 55),
    (10, '0194d000-0000-7000-8001-000000000010', '백엔드 취준 모임',     'CODING',        240, 12, 25,  8, NULL,
         'CS 면접 질문 하루 3개 + 프로젝트 리팩터링', 15);

INSERT INTO study_rooms (id, host_id, created_by, creation_key, name, category, goal_minutes, capacity,
                         password_hash, description, status, created_at, updated_at)
SELECT r.id, u.id, u.id, UUID(), r.name, r.category, r.goal_minutes, r.capacity, r.password_hash, r.description,
       'OPEN', @midnight - INTERVAL r.created_days DAY + INTERVAL 10 HOUR,
       @midnight - INTERVAL r.created_days DAY + INTERVAL 10 HOUR
FROM seed_rooms r JOIN seed_users u ON u.slot = r.host_slot;

-- 멤버 선정: 방장, 고정 멤버(1번 방에 B, 2번 방에 A), 나머지는 방마다 섞은 순서로 채움
CREATE TEMPORARY TABLE seed_room_picks (room_no INT NOT NULL, slot INT NOT NULL, PRIMARY KEY (room_no, slot));
INSERT INTO seed_room_picks SELECT no, host_slot FROM seed_rooms;
INSERT INTO seed_room_picks VALUES (1, 2), (2, 1);
INSERT INTO seed_room_picks (room_no, slot)
SELECT room_no, slot FROM (
    SELECT r.no AS room_no, u.slot, r.member_target - IF(r.no IN (1, 2), 2, 1) AS remaining,
           ROW_NUMBER() OVER (PARTITION BY r.no ORDER BY CRC32(CONCAT('room:', r.no, ':', u.slot))) AS pick
    FROM seed_rooms r
    JOIN seed_users u ON u.role = 'USER' AND u.slot >= 3 AND u.slot <> r.host_slot
) ranked
WHERE pick <= remaining;

CREATE TEMPORARY TABLE seed_members AS
SELECT UUID() AS id, p.room_no, r.id AS room_id, u.slot, u.id AS user_id, u.nickname,
       (u.slot = r.host_slot) AS is_host,
       IF(u.slot = r.host_slot, sr.created_at,
          LEAST(GREATEST(sr.created_at, u.created_at) + INTERVAL (CRC32(CONCAT('join:', p.room_no, ':', u.slot)) % 72) HOUR,
                @now - INTERVAL 2 HOUR)) AS joined_at,
       IF(CRC32(CONCAT('msg:', p.room_no, ':', u.slot)) % 100 < 55,
          ELT(1 + CRC32(CONCAT('msgt:', u.slot)) % 8, '오늘도 입관!', '합격까지 달린다', '기출 3회독 중',
              '아침형 인간 도전', '조용히 열공', '모르는 건 질문 환영', '이번 달 목표 100시간', '꾸준함이 무기'),
          NULL) AS status_message,
       ELT(1 + CRC32(CONCAT('pet:', u.slot)) % 3, 'WHITE', 'GOLD', 'INK') AS pet_look
FROM seed_room_picks p
JOIN seed_rooms r ON r.no = p.room_no
JOIN seed_users u ON u.slot = p.slot
JOIN study_rooms sr ON sr.id = r.id;

INSERT INTO room_members (id, room_id, user_id, nickname, status_message, display_mode, pet_look,
                          joined_at, last_entered_at, updated_at)
SELECT id, room_id, user_id, nickname, status_message, 'PET', pet_look, joined_at, joined_at, joined_at
FROM seed_members;

-- 최근 2주 수련 중 일부를 수련방 입장 기록으로 연결 (한 수련은 한 방에만)
CREATE TEMPORARY TABLE seed_visits AS
SELECT UUID() AS id, picked.* FROM (
    SELECT m.room_id, m.id AS member_id, s.user_id,
           s.started_at - INTERVAL 1 MINUTE AS joined_at, s.ended_at + INTERVAL 1 MINUTE AS left_at,
           ROW_NUMBER() OVER (PARTITION BY s.session_id ORDER BY CRC32(CONCAT('visit:', CONVERT(s.session_id USING utf8mb4), ':', m.room_no))) AS pick
    FROM seed_sessions s
    JOIN seed_members m ON m.user_id = s.user_id AND s.started_at > m.joined_at + INTERVAL 2 MINUTE
    WHERE s.d <= 13 AND CRC32(CONCAT('enter:', CONVERT(s.session_id USING utf8mb4))) % 100 < 45
) picked
WHERE pick = 1 AND left_at < @now;

INSERT INTO room_participations (id, room_id, user_id, member_id, video_consented_at, joined_at, left_at, leave_reason)
SELECT id, room_id, user_id, member_id, NULL, joined_at, left_at, 'LEFT' FROM seed_visits;

UPDATE room_members m
JOIN (SELECT member_id, MAX(joined_at) AS last_joined FROM room_participations GROUP BY member_id) p
  ON p.member_id = m.id
SET m.last_entered_at = p.last_joined, m.updated_at = p.last_joined;

-- 공지 (첫 공지 고정) · 답글
CREATE TEMPORARY TABLE seed_notices AS
SELECT UUID() AS id, n.room_no, r.id AS room_id, m.id AS author_member_id, m.user_id AS author_user_id,
       n.body, n.pinned, @midnight - INTERVAL n.days_ago DAY + INTERVAL 11 HOUR AS created_at
FROM (
    SELECT 1 AS room_no, 1 AS pinned, 28 AS days_ago, '입관 규칙: 하루 4시간 순공, 휴대폰은 가방에. 결석 3회면 퇴출!' AS body
    UNION ALL SELECT 1, 0, 6, '이번 주 SQLD 모의고사 범위는 2과목 전체입니다.'
    UNION ALL SELECT 1, 0, 1, '내일 아침 7시 단체 입관해요. 늦잠 금지 🙏'
    UNION ALL SELECT 2, 1, 40, 'LC 1세트 + RC 1세트 풀고 점수를 답글로 남겨 주세요.'
    UNION ALL SELECT 2, 0, 3, '다음 정기시험 접수 마감이 다가와요.'
    UNION ALL SELECT 3, 1, 45, '목표 8시간. 점심·저녁은 각 1시간 이내로.'
    UNION ALL SELECT 4, 1, 25, '화·금 저녁 8시 모의고사 같이 풀어요.'
    UNION ALL SELECT 5, 1, 30, '푼 문제 링크를 답글로 공유해요.'
    UNION ALL SELECT 5, 0, 2, '이번 주 주제: 그래프 탐색'
    UNION ALL SELECT 6, 1, 20, '읽은 책 제목과 한 줄 감상을 남겨 주세요.'
    UNION ALL SELECT 7, 1, 35, '밤 9시 이후 입관하는 방이에요. 비밀번호는 바꾸지 않습니다.'
    UNION ALL SELECT 8, 1, 18, '정원 6명 고정. 탈퇴자 생기면 공지할게요.'
    UNION ALL SELECT 9, 1, 50, '실기 기출 10개년 회독표 공유합니다.'
    UNION ALL SELECT 10, 1, 12, '매일 CS 질문 3개씩, 답변은 답글로.'
    UNION ALL SELECT 10, 0, 4, '이번 주 금요일 모의 면접 진행해요.'
) n
JOIN seed_rooms r ON r.no = n.room_no
JOIN seed_members m ON m.room_no = n.room_no AND m.is_host = 1;

INSERT INTO room_notices (id, room_id, author_member_id, body, pinned, created_at, updated_at)
SELECT id, room_id, author_member_id, body, pinned, created_at, created_at FROM seed_notices;

INSERT INTO room_notice_replies (id, notice_id, author_member_id, body, created_at)
SELECT UUID(), notice_id, member_id,
       ELT(1 + CRC32(CONCAT('reply:', CONVERT(notice_id USING utf8mb4), ':', CONVERT(member_id USING utf8mb4))) % 8, '확인했습니다!', '좋아요 👍', '참여할게요',
           '오늘 인증 완료', '감사합니다', '저도 같이 할게요', '내일부터 지킬게요', '점수 올랐어요!'),
       created_at + INTERVAL (pick * 37) MINUTE
FROM (
    SELECT n.id AS notice_id, n.created_at, m.id AS member_id,
           ROW_NUMBER() OVER (PARTITION BY n.id ORDER BY CRC32(CONCAT('replier:', CONVERT(n.id USING utf8mb4), ':', m.slot))) AS pick
    FROM seed_notices n
    JOIN seed_members m ON m.room_no = n.room_no AND m.is_host = 0 AND m.joined_at < n.created_at
) replies
WHERE pick <= 2 AND created_at + INTERVAL (pick * 37) MINUTE < @now;

-- 활동 기록: 방 생성 · 멤버 가입 · 입장/퇴장 · 공지
INSERT INTO room_activity_logs (id, room_id, user_id, type, created_at)
SELECT UUID(), room_id, user_id, IF(is_host, 'ROOM_CREATED', 'MEMBER_JOINED'), joined_at FROM seed_members;

INSERT INTO room_activity_logs (id, room_id, user_id, type, created_at)
SELECT UUID(), v.room_id, v.user_id, t.type, IF(t.type = 'JOINED', v.joined_at, v.left_at)
FROM seed_visits v CROSS JOIN (SELECT 'JOINED' AS type UNION ALL SELECT 'LEFT') t;

INSERT INTO room_activity_logs (id, room_id, user_id, type, created_at)
SELECT UUID(), room_id, author_user_id, 'NOTICE_POSTED', created_at FROM seed_notices;

-- ---------------------------------------------------------------------
-- 11. 화산파 랭킹 집계 (RankingDao.rankMembers와 같은 대상·점수)
--     3시간 전 슬롯과 현재 슬롯 두 번 → 그사이 수련만큼 순위 변동(▲▼) 표시
--     화면은 가장 최근 집계와 바로 이전 집계를 비교한다(RankingQueryService).
-- ---------------------------------------------------------------------
SET @cap  = @hour - INTERVAL 3 HOUR + INTERVAL 30 SECOND;
SET @slot = @hour - INTERVAL 3 HOUR;
SET @wk   = DATE(@cap + INTERVAL 9 HOUR) - INTERVAL WEEKDAY(DATE(@cap + INTERVAL 9 HOUR)) DAY;
SET @wk_from = CAST(@wk AS DATETIME) - INTERVAL 9 HOUR;

INSERT INTO ranking_snapshot_runs (hour_slot, captured_at, week_start, member_count)
SELECT @slot, @cap, @wk, COUNT(*) FROM users WHERE sect_code = 'HWASAN' AND status = 'ACTIVE' AND role = 'USER';

INSERT INTO ranking_snapshots (hour_slot, period_type, user_id, display_position, ranking, score,
                               total_inner_power, realm_code, week_focus_seconds)
WITH eligible AS (
    SELECT u.id, COALESCE(SUM(l.amount), 0) AS power
    FROM users u LEFT JOIN inner_power_ledger l ON l.user_id = u.id AND l.created_at < @cap
    WHERE u.sect_code = 'HWASAN' AND u.status = 'ACTIVE' AND u.role = 'USER'
    GROUP BY u.id
), graded AS (
    SELECT id, power,
           ELT(1 + (power >= 1000) + (power >= 3000) + (power >= 8000) + (power >= 15000) + (power >= 30000)
                 + (power >= 50000) + (power >= 80000),
               'SAMRYU', 'IRYU', 'ILRYU', 'JEOLJEONG', 'CHOJEOLJEONG', 'HWAGYEONG', 'HYEONGYEONG', 'SAENGSAGYEONG') AS realm_code
    FROM eligible
), weekly_power AS (
    SELECT l.user_id, SUM(l.amount) AS amount FROM inner_power_ledger l JOIN graded g ON g.id = l.user_id
    WHERE l.created_at >= @wk_from AND l.created_at < @cap
    GROUP BY l.user_id HAVING SUM(l.amount) > 0
), scores AS (
    SELECT 'TOTAL' AS period_type, id AS user_id, power AS score, power, realm_code FROM graded WHERE power > 0
    UNION ALL
    SELECT 'WEEK', g.id, w.amount, g.power, g.realm_code FROM graded g JOIN weekly_power w ON w.user_id = g.id
), weekly_focus AS (
    SELECT s.user_id, SUM(TIMESTAMPDIFF(SECOND, GREATEST(g.started_at, @wk_from), LEAST(g.ended_at, @cap))) AS seconds
    FROM focus_sessions s JOIN focus_segments g ON g.session_id = s.id AND g.state = 'FOCUS'
    WHERE s.status = 'ENDED' AND s.ended_at > @wk_from AND s.ended_at <= @cap
      AND g.started_at < @cap AND g.ended_at > @wk_from
    GROUP BY s.user_id
)
SELECT @slot, s.period_type, s.user_id,
       ROW_NUMBER() OVER (PARTITION BY s.period_type ORDER BY s.score DESC, s.user_id),
       RANK() OVER (PARTITION BY s.period_type ORDER BY s.score DESC),
       s.score, s.power, s.realm_code, COALESCE(w.seconds, 0)
FROM scores s LEFT JOIN weekly_focus w ON w.user_id = s.user_id;

SET @cap  = @now;
SET @slot = @hour;
SET @wk   = @week;
SET @wk_from = CAST(@wk AS DATETIME) - INTERVAL 9 HOUR;

INSERT INTO ranking_snapshot_runs (hour_slot, captured_at, week_start, member_count)
SELECT @slot, @cap, @wk, COUNT(*) FROM users WHERE sect_code = 'HWASAN' AND status = 'ACTIVE' AND role = 'USER';

INSERT INTO ranking_snapshots (hour_slot, period_type, user_id, display_position, ranking, score,
                               total_inner_power, realm_code, week_focus_seconds)
WITH eligible AS (
    SELECT u.id, COALESCE(SUM(l.amount), 0) AS power
    FROM users u LEFT JOIN inner_power_ledger l ON l.user_id = u.id AND l.created_at < @cap
    WHERE u.sect_code = 'HWASAN' AND u.status = 'ACTIVE' AND u.role = 'USER'
    GROUP BY u.id
), graded AS (
    SELECT id, power,
           ELT(1 + (power >= 1000) + (power >= 3000) + (power >= 8000) + (power >= 15000) + (power >= 30000)
                 + (power >= 50000) + (power >= 80000),
               'SAMRYU', 'IRYU', 'ILRYU', 'JEOLJEONG', 'CHOJEOLJEONG', 'HWAGYEONG', 'HYEONGYEONG', 'SAENGSAGYEONG') AS realm_code
    FROM eligible
), weekly_power AS (
    SELECT l.user_id, SUM(l.amount) AS amount FROM inner_power_ledger l JOIN graded g ON g.id = l.user_id
    WHERE l.created_at >= @wk_from AND l.created_at < @cap
    GROUP BY l.user_id HAVING SUM(l.amount) > 0
), scores AS (
    SELECT 'TOTAL' AS period_type, id AS user_id, power AS score, power, realm_code FROM graded WHERE power > 0
    UNION ALL
    SELECT 'WEEK', g.id, w.amount, g.power, g.realm_code FROM graded g JOIN weekly_power w ON w.user_id = g.id
), weekly_focus AS (
    SELECT s.user_id, SUM(TIMESTAMPDIFF(SECOND, GREATEST(g.started_at, @wk_from), LEAST(g.ended_at, @cap))) AS seconds
    FROM focus_sessions s JOIN focus_segments g ON g.session_id = s.id AND g.state = 'FOCUS'
    WHERE s.status = 'ENDED' AND s.ended_at > @wk_from AND s.ended_at <= @cap
      AND g.started_at < @cap AND g.ended_at > @wk_from
    GROUP BY s.user_id
)
SELECT @slot, s.period_type, s.user_id,
       ROW_NUMBER() OVER (PARTITION BY s.period_type ORDER BY s.score DESC, s.user_id),
       RANK() OVER (PARTITION BY s.period_type ORDER BY s.score DESC),
       s.score, s.power, s.realm_code, COALESCE(w.seconds, 0)
FROM scores s LEFT JOIN weekly_focus w ON w.user_id = s.user_id;

COMMIT;

-- ---------------------------------------------------------------------
-- 12. 결과 요약
-- ---------------------------------------------------------------------
SELECT 'users' AS tbl, COUNT(*) AS cnt FROM users
UNION ALL SELECT 'focus_sessions', COUNT(*) FROM focus_sessions
UNION ALL SELECT 'focus_segments', COUNT(*) FROM focus_segments
UNION ALL SELECT 'session_events', COUNT(*) FROM session_events
UNION ALL SELECT 'session_rewards', COUNT(*) FROM session_rewards
UNION ALL SELECT 'quest_claims', COUNT(*) FROM quest_claims
UNION ALL SELECT 'inner_power_ledger', COUNT(*) FROM inner_power_ledger
UNION ALL SELECT 'plans', COUNT(*) FROM plans
UNION ALL SELECT 'study_rooms', COUNT(*) FROM study_rooms
UNION ALL SELECT 'room_members', COUNT(*) FROM room_members
UNION ALL SELECT 'room_participations', COUNT(*) FROM room_participations
UNION ALL SELECT 'room_notices', COUNT(*) FROM room_notices
UNION ALL SELECT 'ranking_snapshots', COUNT(*) FROM ranking_snapshots;

SELECT g.realm_code, COUNT(*) AS users FROM user_growth g JOIN users u ON u.id = g.user_id AND u.role = 'USER'
GROUP BY g.realm_code ORDER BY MIN(g.inner_power);

SELECT u.nickname, g.inner_power, g.realm_code,
       (SELECT COUNT(*) FROM focus_sessions s WHERE s.user_id = u.id) AS sessions,
       (SELECT r.ranking FROM ranking_snapshots r WHERE r.user_id = u.id AND r.hour_slot = @hour AND r.period_type = 'TOTAL') AS total_rank,
       (SELECT r.ranking FROM ranking_snapshots r WHERE r.user_id = u.id AND r.hour_slot = @hour AND r.period_type = 'WEEK') AS week_rank
FROM users u JOIN user_growth g ON g.user_id = u.id
WHERE u.id IN (@user_a, @user_b);

DROP TEMPORARY TABLE IF EXISTS seed_days, seed_users, seed_exams, seed_subjects, seed_sessions, seed_quests,
    seed_ledger, seed_ledger_cum, seed_rooms, seed_room_picks, seed_members, seed_visits, seed_notices;
