-- MySQL 8.4 로컬 개발 DB 전용. Flyway V5 이상과 local 백엔드가 만든
-- '테스트 계정 A', '테스트 계정 B'가 필요합니다. mysql 클라이언트에서 --force 없이 실행합니다.
-- 실행 중 오류가 나면 같은 연결에서 ROLLBACK;을 실행한 뒤 파일 전체를 다시 실행합니다.
-- 최초 실행일(한국 날짜)을 기준으로 기록을 추가합니다. 재실행하면 기존 기록은 유지하고
-- 현재 정각 슬롯의 랭킹을 다시 계산합니다. 수정한 설정과 기존 계획은 유지합니다.
SET NAMES utf8mb4 COLLATE utf8mb4_0900_bin;
USE wuxiamate;

DROP TEMPORARY TABLE IF EXISTS dev_seed_users, dev_seed_sessions, dev_seed_subjects, dev_seed_exams;
CREATE TEMPORARY TABLE dev_seed_users (
    slot INT PRIMARY KEY,
    user_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    subject_name VARCHAR(40) NOT NULL,
    subject_color VARCHAR(10) NOT NULL,
    exam_name VARCHAR(40) NOT NULL,
    goal_minutes INT NOT NULL,
    environment JSON NOT NULL
);
CREATE TEMPORARY TABLE dev_seed_subjects (
    slot INT NOT NULL,
    subject_no INT NOT NULL,
    name VARCHAR(40) NOT NULL,
    color_key VARCHAR(10) NOT NULL,
    exam_no INT,
    activity VARCHAR(40) NOT NULL,
    PRIMARY KEY (slot, subject_no)
);
CREATE TEMPORARY TABLE dev_seed_exams (
    slot INT NOT NULL,
    exam_no INT NOT NULL,
    name VARCHAR(40) NOT NULL,
    days_until INT NOT NULL,
    PRIMARY KEY (slot, exam_no)
);

START TRANSACTION;

SET @seed_now = UTC_TIMESTAMP(6);
SET @seed_today = DATE(@seed_now + INTERVAL 9 HOUR);
SET @seed_week = @seed_today - INTERVAL WEEKDAY(@seed_today) DAY;
SET @seed_week_utc = CAST(@seed_week AS DATETIME) - INTERVAL 9 HOUR;
SET @seed_hour = CAST(DATE_FORMAT(@seed_now, '%Y-%m-%d %H:00:00') AS DATETIME);

-- 기존 계정의 UUID를 사용합니다. 계정이 빠져 있으면 NOT NULL 오류로 중단합니다.
INSERT INTO dev_seed_users VALUES
    (1, (SELECT id FROM users WHERE nickname_lower = '테스트 계정 a' AND status = 'ACTIVE' AND role = 'USER'),
     '[시드] 데이터베이스', 'PINE', '[시드] SQLD', 60,
     JSON_OBJECT('prepare', JSON_OBJECT('environment', JSON_OBJECT('place', 'cave', 'sound', '빗소리', 'volume', 35)))),
    (2, (SELECT id FROM users WHERE nickname_lower = '테스트 계정 b' AND status = 'ACTIVE' AND role = 'USER'),
     '[시드] 알고리즘', 'CRIMSON', '[시드] 코딩 테스트', 90,
     JSON_OBJECT('prepare', JSON_OBJECT('environment', JSON_OBJECT('place', 'waterfall', 'sound', '바람 소리', 'volume', 50))));

SELECT u.nickname FROM users u JOIN dev_seed_users d ON d.user_id = u.id ORDER BY u.id FOR UPDATE;

SELECT MAX(CASE WHEN slot = 1 THEN user_id END), MAX(CASE WHEN slot = 2 THEN user_id END)
INTO @seed_user_a, @seed_user_b
FROM dev_seed_users;

INSERT INTO user_settings (user_id, training_setup, updated_at)
SELECT d.user_id, d.environment, @seed_now FROM dev_seed_users d
WHERE NOT EXISTS (SELECT 1 FROM user_settings s WHERE s.user_id = d.user_id);

-- Safe Updates 모드에서도 대상 계정의 기본 키로 범위를 지정합니다.
UPDATE user_settings s FORCE INDEX (PRIMARY) JOIN dev_seed_users d ON d.user_id = s.user_id
SET s.training_setup = d.environment, s.updated_at = @seed_now, s.version = s.version + 1
WHERE s.user_id IN (@seed_user_a, @seed_user_b)
  AND s.version = 0 AND JSON_LENGTH(s.training_setup) = 0;

INSERT INTO user_daily_goals (id, user_id, goal_minutes, effective_from)
SELECT UUID(), d.user_id, d.goal_minutes, @seed_today - INTERVAL 28 DAY FROM dev_seed_users d
WHERE NOT EXISTS (SELECT 1 FROM user_daily_goals g WHERE g.user_id = d.user_id);

INSERT INTO dev_seed_subjects (slot, subject_no, name, color_key, exam_no, activity)
SELECT slot, 1, subject_name, subject_color, 1, IF(slot = 1, '조인 쿼리 실습', '그래프 탐색 풀이')
FROM dev_seed_users;

INSERT INTO dev_seed_subjects VALUES
    (1, 2, '[시드] SQL 실습', 'CRIMSON', 1, '윈도 함수 연습'),
    (1, 3, '[시드] 운영체제', 'INK', 2, '스케줄링 비교'),
    (1, 4, '[시드] 컴퓨터 네트워크', 'SAND', 2, 'HTTP 요청 흐름 정리'),
    (1, 5, '[시드] 소프트웨어 설계', 'PINE', 2, '설계 패턴 사례 읽기'),
    (1, 6, '[시드] 영어 독해', 'CRIMSON', 3, '지문 요약'),
    (1, 7, '[시드] 영어 듣기', 'INK', 3, '실전 듣기 문제'),
    (1, 8, '[시드] 확률과 통계', 'SAND', NULL, '분포 공식 복습'),
    (2, 2, '[시드] 자료구조', 'PINE', 1, '힙과 우선순위 큐 실습'),
    (2, 3, '[시드] Java', 'INK', 1, '컬렉션 빈출 문제'),
    (2, 4, '[시드] 스프링 백엔드', 'SAND', 2, '트랜잭션 실습'),
    (2, 5, '[시드] 웹 보안', 'CRIMSON', 2, '인증과 세션 정리'),
    (2, 6, '[시드] 리눅스', 'PINE', 3, '파일 권한 실습'),
    (2, 7, '[시드] 클라우드 기초', 'INK', 3, '가상 네트워크 구성'),
    (2, 8, '[시드] 기술 문서 작성', 'SAND', NULL, '프로젝트 회고 초안');

INSERT INTO dev_seed_exams (slot, exam_no, name, days_until)
SELECT slot, 1, exam_name, 14 + slot * 7 FROM dev_seed_users;

INSERT INTO dev_seed_exams VALUES
    (1, 2, '[시드] 정보처리기사 필기', 35),
    (1, 3, '[시드] TOEIC 모의고사', 10),
    (2, 2, '[시드] 백엔드 기술 면접', 12),
    (2, 3, '[시드] 리눅스 실기 평가', 40);

INSERT INTO subjects (id, user_id, name, color_key, sort_order)
SELECT UUID(), d.user_id, seed.name, seed.color_key, seed.subject_no - 1
FROM dev_seed_users d JOIN dev_seed_subjects seed ON seed.slot = d.slot
WHERE NOT EXISTS (SELECT 1 FROM subjects s WHERE s.user_id = d.user_id AND s.name = seed.name);

INSERT INTO exams (id, user_id, name, exam_date)
SELECT UUID(), d.user_id, seed.name, @seed_today + INTERVAL seed.days_until DAY
FROM dev_seed_users d JOIN dev_seed_exams seed ON seed.slot = d.slot
WHERE NOT EXISTS (SELECT 1 FROM exams e WHERE e.user_id = d.user_id AND e.name = seed.name);

INSERT INTO exam_subjects (exam_id, subject_id)
SELECT e.id, s.id FROM dev_seed_users d
JOIN dev_seed_subjects subject_seed ON subject_seed.slot = d.slot
JOIN dev_seed_exams exam_seed ON exam_seed.slot = d.slot AND exam_seed.exam_no = subject_seed.exam_no
JOIN exams e ON e.user_id = d.user_id AND e.name = exam_seed.name AND e.deleted_at IS NULL
JOIN subjects s ON s.user_id = d.user_id AND s.name = subject_seed.name
WHERE NOT EXISTS (SELECT 1 FROM exam_subjects x WHERE x.exam_id = e.id AND x.subject_id = s.id);

-- 한국 시간 오늘 19:00, 내일 19:00, 모레 20:00. 기존 일정과 겹치는 칸은 건너뜁니다.
INSERT INTO plans (id, user_id, subject_id, exam_id, title, color_key, starts_at, ends_at, target_minutes)
WITH slots AS (
    SELECT 0 AS day_offset, 10 AS utc_hour, '개념 복습' AS label, 'BLUE' AS color_key, 35 AS goal
    UNION ALL SELECT 1, 10, '기출 풀이', 'GREEN', 45
    UNION ALL SELECT 2, 11, '오답 정리', 'PURPLE', 30
), candidates AS (
    SELECT CONCAT('01944d00-0001-7000-8000-', LPAD(d.slot * 10 + p.day_offset, 12, '0')) AS id,
           d.user_id, s.id AS subject_id, e.id AS exam_id, CONCAT('[시드] ', p.label) AS title,
           p.color_key, CAST(@seed_today AS DATETIME) + INTERVAL p.day_offset DAY + INTERVAL p.utc_hour HOUR AS starts_at,
           p.goal
    FROM dev_seed_users d CROSS JOIN slots p
    JOIN subjects s ON s.user_id = d.user_id AND s.name = d.subject_name
    JOIN exams e ON e.user_id = d.user_id AND e.name = d.exam_name AND e.deleted_at IS NULL
)
SELECT c.id, c.user_id, c.subject_id, c.exam_id, c.title, c.color_key, c.starts_at, c.starts_at + INTERVAL 1 HOUR, c.goal
FROM candidates c
WHERE NOT EXISTS (SELECT 1 FROM plans p WHERE p.id = c.id)
  AND NOT EXISTS (
    SELECT 1 FROM plans p WHERE p.user_id = c.user_id AND p.deleted_at IS NULL
      AND p.starts_at < c.starts_at + INTERVAL 1 HOUR AND p.ends_at > c.starts_at
  );

-- 최근 6일과 앞으로 13일을 포함해 하루 두 칸을 추가합니다. 시각은 한국 시간 기준입니다.
-- 오전 09:00/09:30/10:00, 오후 15:30/16:00/16:30 사이에서 시간과 목표를 바꿉니다.
INSERT INTO plans (id, user_id, subject_id, exam_id, title, color_key, starts_at, ends_at, target_minutes)
WITH RECURSIVE days AS (
    SELECT 0 AS day_no
    UNION ALL SELECT day_no + 1 FROM days WHERE day_no < 19
), blocks AS (
    SELECT 0 AS block_no, 540 AS local_minute
    UNION ALL SELECT 1, 930
), candidates AS (
    SELECT CONCAT('01944d00-0003-7000-8000-', LPAD(d.slot * 100 + p.day_no * 2 + b.block_no, 12, '0')) AS id,
           d.user_id, s.id AS subject_id, e.id AS exam_id,
           CONCAT('[시드] ', SUBSTRING(seed.name, 6), ' · ', seed.activity) AS title,
           ELT(seed.subject_no, 'BLUE', 'GREEN', 'PURPLE', 'NAVY', 'ORANGE', 'RED', 'YELLOW', 'BLACK') AS seed_color,
           CAST(@seed_today AS DATETIME) + INTERVAL (p.day_no - 6) DAY
             + INTERVAL (b.local_minute + 30 * MOD(p.day_no + d.slot, 3) - 540) MINUTE AS starts_at,
           ELT(MOD(p.day_no + b.block_no + d.slot, 4) + 1, 45, 60, 75, 90) + 0 AS duration,
           ELT(MOD(p.day_no + b.block_no + d.slot, 4) + 1, 30, 45, 55, 70) + 0 AS goal
    FROM dev_seed_users d CROSS JOIN days p CROSS JOIN blocks b
    JOIN dev_seed_subjects seed ON seed.slot = d.slot
      AND seed.subject_no = 1 + MOD(p.day_no * 2 + b.block_no + d.slot, 8)
    JOIN subjects s ON s.user_id = d.user_id AND s.name = seed.name
    LEFT JOIN dev_seed_exams exam_seed ON exam_seed.slot = d.slot AND exam_seed.exam_no = seed.exam_no
    LEFT JOIN exams e ON e.user_id = d.user_id AND e.name = exam_seed.name AND e.deleted_at IS NULL
)
SELECT c.id, c.user_id, c.subject_id, c.exam_id, c.title, c.seed_color,
       c.starts_at, c.starts_at + INTERVAL c.duration MINUTE, c.goal
FROM candidates c
WHERE NOT EXISTS (SELECT 1 FROM plans p WHERE p.id = c.id)
  AND NOT EXISTS (
    SELECT 1 FROM plans p WHERE p.user_id = c.user_id AND p.deleted_at IS NULL
      AND p.starts_at < c.starts_at + INTERVAL c.duration MINUTE AND p.ends_at > c.starts_at
  );

-- 통계는 종료 세션에 딸린 FOCUS 구간을 집계합니다. 누적과 주간 랭킹은 내공 잔액과 원장을 각각 사용합니다.
-- 이날까지의 기록을 여러 주에 배치하며, 최신 회차에서는 두 사용자의 주간 점수가 달라집니다.
CREATE TEMPORARY TABLE dev_seed_sessions AS
WITH samples AS (
    SELECT 1 AS slot, 1 AS sample, 14 AS days_ago, 55 AS minutes, 5 AS away, 45 AS target
    UNION ALL SELECT 1, 2, 9, 50, 10, 50
    UNION ALL SELECT 1, 3, 3, 40,  5, 45
    UNION ALL SELECT 1, 4, 1, 52,  8, 45
    UNION ALL SELECT 1, 5, 0, 38,  6, 30
    UNION ALL SELECT 2, 1, 12, 35,  0, NULL
    UNION ALL SELECT 2, 2,  6, 27, 18, 30
    UNION ALL SELECT 2, 3,  2, 54,  0, NULL
    UNION ALL SELECT 2, 4,  0, 68,  7, 55
), candidates AS (
    SELECT d.slot * 10 + a.sample AS sample_key, d.user_id, s.id AS subject_id, e.id AS exam_id,
           CONCAT('01944d00-0002-7000-8000-', LPAD(d.slot * 10 + a.sample, 12, '0')) AS session_id,
           a.sample, a.minutes, a.away, a.target,
           CASE WHEN a.days_ago = 0 THEN CAST(@seed_now - INTERVAL 1 MINUTE AS DATETIME)
                ELSE CAST(@seed_today AS DATETIME) - INTERVAL a.days_ago DAY + INTERVAL (a.sample + 2) HOUR
           END AS ended_at,
           CASE WHEN a.target IS NULL THEN 1.00 WHEN a.minutes / (a.minutes + a.away) < 0.70 THEN 0.50
                WHEN a.minutes >= a.target THEN 1.20 ELSE 1.00 END AS multiplier
    FROM samples a JOIN dev_seed_users d ON d.slot = a.slot
    JOIN subjects s ON s.user_id = d.user_id AND s.name = d.subject_name
    LEFT JOIN exams e ON e.user_id = d.user_id AND e.name = d.exam_name AND e.deleted_at IS NULL
)
SELECT c.*, c.ended_at - INTERVAL (c.minutes + c.away) MINUTE AS started_at,
       c.ended_at - INTERVAL c.away MINUTE AS focus_ended_at,
       FLOOR(c.minutes * c.multiplier) AS reward,
       COALESCE((SELECT MAX(s.round_no) FROM focus_sessions s WHERE s.user_id = c.user_id), 0)
         + ROW_NUMBER() OVER (PARTITION BY c.user_id ORDER BY c.sample) AS round_no
FROM candidates c
WHERE NOT EXISTS (SELECT 1 FROM focus_sessions s WHERE s.id = c.session_id);

INSERT INTO focus_sessions (
    id, user_id, round_no, client_key, kind, title, subject_id, exam_id, target_seconds, place_code,
    current_state, state_changed_at, status, end_reason, client_platform, client_device_id, started_at,
    ended_at, last_seen_at, focus_seconds, away_seconds, unknown_seconds, paused_seconds, away_count,
    calc_version, calculated_at
)
SELECT session_id, user_id, round_no, UUID(), IF(target IS NULL, 'BREATHING', 'SECLUSION'),
       CONCAT('[시드] 수련 기록 ', sample), subject_id, exam_id, target * 60, IF(target IS NULL, 'YARD', 'CAVE'),
       IF(away > 0, 'AWAY', 'FOCUS'), IF(away > 0, focus_ended_at, started_at), 'ENDED', 'USER',
       'PC_WEB', 'dev-seed-ab', started_at, ended_at, ended_at, minutes * 60, away * 60, 0, 0,
       IF(away > 0, 1, 0), 1, ended_at
FROM dev_seed_sessions;

INSERT INTO session_events (id, session_id, event_id, seq, type, source, reason, occurred_at, created_at)
SELECT UUID(), s.session_id, UUID(), e.seq, e.type, IF(e.seq = 2, 'AI', 'USER'),
       IF(e.seq = 2, 'OTHER', NULL),
       CASE e.seq WHEN 1 THEN s.started_at WHEN 2 THEN s.focus_ended_at ELSE s.ended_at END,
       CASE e.seq WHEN 1 THEN s.started_at WHEN 2 THEN s.focus_ended_at ELSE s.ended_at END
FROM dev_seed_sessions s CROSS JOIN (
    SELECT 1 AS seq, 'START' AS type UNION ALL SELECT 2, 'AWAY' UNION ALL SELECT 3, 'END'
) e
WHERE e.seq <> 2 OR s.away > 0;

INSERT INTO focus_segments (id, session_id, seq, state, reason, started_at, ended_at, seconds)
SELECT UUID(), s.session_id, g.seq, IF(g.seq = 1, 'FOCUS', 'AWAY'), IF(g.seq = 1, NULL, 'OTHER'),
       IF(g.seq = 1, s.started_at, s.focus_ended_at), IF(g.seq = 1, s.focus_ended_at, s.ended_at),
       IF(g.seq = 1, s.minutes, s.away) * 60
FROM dev_seed_sessions s CROSS JOIN (SELECT 1 AS seq UNION ALL SELECT 2) g
WHERE g.seq = 1 OR s.away > 0;

INSERT INTO session_rewards (id, session_id, user_id, status, amount, base_minutes, multiplier, goal_reached,
                             penalized, rule_version, calc_input, created_at, updated_at)
SELECT UUID(), session_id, user_id, 'GRANTED', reward, minutes, multiplier,
       COALESCE(minutes >= target, FALSE), multiplier = 0.50, 'v1',
       JSON_OBJECT('kind', IF(target IS NULL, 'BREATHING', 'SECLUSION'), 'focusSeconds', minutes * 60,
                   'targetSeconds', target * 60, 'focusRate', FLOOR(minutes * 100 / (minutes + away)), 'calcVersion', 1),
       ended_at, ended_at
FROM dev_seed_sessions;

INSERT INTO inner_power_ledger (id, user_id, entry_type, amount, session_reward_id, created_at)
SELECT UUID(), s.user_id, 'SESSION_REWARD', s.reward, r.id, s.ended_at
FROM dev_seed_sessions s JOIN session_rewards r ON r.session_id = s.session_id;

INSERT INTO user_growth (user_id, inner_power, realm_code, updated_at)
SELECT credits.user_id, credits.power, 'SAMRYU', @seed_now
FROM (SELECT user_id, SUM(reward) AS power FROM dev_seed_sessions GROUP BY user_id) credits
ON DUPLICATE KEY UPDATE
    inner_power = user_growth.inner_power + credits.power,
    version = user_growth.version + 1, updated_at = @seed_now;

-- 성장 캐시가 경지 임계값을 넘었으면 기존 경지를 유지하거나 승급합니다.
UPDATE user_growth g FORCE INDEX (PRIMARY) JOIN (SELECT DISTINCT user_id FROM dev_seed_sessions) d ON d.user_id = g.user_id
SET g.realm_code = ELT(GREATEST(FIELD(g.realm_code, 'SAMRYU', 'IRYU', 'ILRYU', 'JEOLJEONG', 'CHOJEOLJEONG',
                                                  'HWAGYEONG', 'HYEONGYEONG', 'SAENGSAGYEONG'),
    1 + (g.inner_power >= 1000) + (g.inner_power >= 3000) + (g.inner_power >= 8000) + (g.inner_power >= 15000)
      + (g.inner_power >= 30000) + (g.inner_power >= 50000) + (g.inner_power >= 80000)),
    'SAMRYU', 'IRYU', 'ILRYU', 'JEOLJEONG', 'CHOJEOLJEONG', 'HWAGYEONG', 'HYEONGYEONG', 'SAENGSAGYEONG')
WHERE g.user_id IN (@seed_user_a, @seed_user_b);

-- RankingDao.rankMembers와 동일한 대상·점수로 현재 시간대의 스냅숏을 즉시 갱신합니다.
INSERT INTO ranking_snapshot_runs (hour_slot, captured_at, week_start, member_count)
SELECT @seed_hour, @seed_now, @seed_week, COUNT(*) FROM users
WHERE sect_code = 'HWASAN' AND status = 'ACTIVE' AND role = 'USER'
ON DUPLICATE KEY UPDATE captured_at = @seed_now, week_start = @seed_week,
    member_count = (SELECT COUNT(*) FROM users WHERE sect_code = 'HWASAN' AND status = 'ACTIVE' AND role = 'USER');

DELETE FROM ranking_snapshots WHERE hour_slot = @seed_hour;

INSERT INTO ranking_snapshots (hour_slot, period_type, user_id, display_position, ranking, score,
                               total_inner_power, realm_code, week_focus_seconds)
WITH eligible AS (
    SELECT u.id, COALESCE(g.inner_power, 0) AS power, COALESCE(g.realm_code, 'SAMRYU') AS realm_code
    FROM users u LEFT JOIN user_growth g ON g.user_id = u.id
    WHERE u.sect_code = 'HWASAN' AND u.status = 'ACTIVE' AND u.role = 'USER'
), weekly_power AS (
    SELECT l.user_id, SUM(l.amount) AS score FROM inner_power_ledger l JOIN eligible e ON e.id = l.user_id
    WHERE l.created_at >= @seed_week_utc AND l.created_at < @seed_now
    GROUP BY l.user_id HAVING SUM(l.amount) > 0
), scores AS (
    SELECT 'TOTAL' AS period_type, id AS user_id, power AS score, power, realm_code FROM eligible WHERE power > 0
    UNION ALL SELECT 'WEEK', e.id, w.score, e.power, e.realm_code FROM eligible e JOIN weekly_power w ON w.user_id = e.id
), weekly_focus AS (
    SELECT s.user_id, SUM(TIMESTAMPDIFF(SECOND, GREATEST(g.started_at, @seed_week_utc), LEAST(g.ended_at, @seed_now))) AS seconds
    FROM focus_sessions s JOIN focus_segments g ON g.session_id = s.id AND g.state = 'FOCUS'
    WHERE s.status = 'ENDED' AND s.ended_at > @seed_week_utc AND s.ended_at <= @seed_now
      AND g.started_at < @seed_now AND g.ended_at > @seed_week_utc
    GROUP BY s.user_id
)
SELECT @seed_hour, s.period_type, s.user_id,
       ROW_NUMBER() OVER (PARTITION BY s.period_type ORDER BY s.score DESC, s.user_id),
       RANK() OVER (PARTITION BY s.period_type ORDER BY s.score DESC),
       s.score, s.power, s.realm_code, COALESCE(w.seconds, 0)
FROM scores s LEFT JOIN weekly_focus w ON w.user_id = s.user_id;

COMMIT;

SELECT u.nickname, g.inner_power, r.period_type, r.ranking, r.score, r.week_focus_seconds
FROM dev_seed_users d JOIN users u ON u.id = d.user_id
LEFT JOIN user_growth g ON g.user_id = d.user_id
LEFT JOIN ranking_snapshots r ON r.user_id = d.user_id AND r.hour_slot = @seed_hour
ORDER BY d.slot, r.period_type;

DROP TEMPORARY TABLE dev_seed_sessions, dev_seed_subjects, dev_seed_exams, dev_seed_users;
