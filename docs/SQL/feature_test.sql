-- =====================================================================
-- 기능 테스트용 SQL (MySQL 8.4, 로컬 개발 DB 전용)
-- =====================================================================
-- 테스트 항목: docs/TEST/LearningMate_기능테스트.xlsx 의 '사용 SQL' 열
--   S = 테스트 상황 만들기 (데이터 변경), C = 결과 확인 (읽기 전용)
--
-- 사용 순서
--   1. docs/SQL/dev_seed_100.sql 실행 (기존 데이터를 모두 지우고 테스트 데이터 생성)
--   2. 아래 S00 실행 (DB 접속마다 한 번)
--   3. 필요한 블록만 골라 실행. 파일 전체를 한 번에 실행하지 않음
--   4. 원래대로 돌리려면 1번 다시 실행
-- =====================================================================


-- [S00] 공통 변수: 테스트할 계정이 B면 @me를 @b로 변경
SET NAMES utf8mb4 COLLATE utf8mb4_0900_bin;
SET SESSION time_zone = '+00:00';
SET @a  = '0194d000-0000-7000-8000-000000000001';   -- 테스트 계정 A
SET @b  = '0194d000-0000-7000-8000-000000000002';   -- 테스트 계정 B
SET @me = @a;
SET @today = DATE(UTC_TIMESTAMP(6) + INTERVAL 9 HOUR);          -- 한국 날짜
SET @day_from = CAST(@today AS DATETIME(6)) - INTERVAL 9 HOUR;  -- 오늘 0시(한국)의 UTC 시각
SET @room = '0194d000-0000-7000-8001-000000000001';             -- 화산 새벽 수련 (방장 A, 멤버 B)


-- =====================================================================
-- S. 테스트 상황 만들기
-- =====================================================================

-- [S01] 로그인 만료: 이 계정의 로그인 세션 삭제
DELETE FROM SPRING_SESSION WHERE principal_name = @me;

-- [S02] 직업 없는 기존 회원으로 변경
UPDATE users SET occupation = NULL WHERE id = @me;

-- [S03] 약관 재동의 대상으로 변경 (실행 후 로그아웃하고 다시 입장)
UPDATE user_terms_agreements SET terms_version = '2026-12-07' WHERE user_id = @me AND terms_type = 'SERVICE';

-- [S04] 탈퇴 신청 후 31일 지난 계정으로 변경 (탈퇴 신청한 계정만)
UPDATE users SET withdrawn_at = UTC_TIMESTAMP(6) - INTERVAL 31 DAY WHERE id = @me AND status = 'WITHDRAWN';

-- [S05] 과목을 1,000개까지 채우기
SET SESSION cte_max_recursion_depth = 1000;
INSERT INTO subjects (id, user_id, name, color_key, sort_order)
WITH RECURSIVE n AS (SELECT 1 AS i UNION ALL SELECT i + 1 FROM n WHERE i < 1000)
SELECT UUID(), @me, CONCAT('한도 테스트 ', i), 'PINE', 1000 + i
FROM n WHERE i <= 1000 - (SELECT COUNT(*) FROM subjects WHERE user_id = @me);

-- [S06] S05에서 채운 과목 삭제
DELETE FROM subjects WHERE user_id = @me AND name LIKE '한도 테스트 %';

-- [S07] 수련 시간 앞당기기: 진행 중인 수련을 @minutes분 전에 시작한 것으로 변경 (바로 출관해 보상·퀘스트 확인)
SET @minutes = 40;
UPDATE focus_sessions s JOIN session_events e ON e.session_id = s.id AND e.type = 'START'
SET s.started_at = s.started_at - INTERVAL @minutes MINUTE, e.occurred_at = e.occurred_at - INTERVAL @minutes MINUTE
WHERE s.user_id = @me AND s.status = 'ACTIVE';

-- [S08] 장시간 정지·연결 끊김: 진행 중인 수련 전체를 @minutes분 전으로 이동
--       2분 공백은 5, 1시간 자동 종료는 65. 연결 끊김은 작업 관리자로 브라우저를 강제 종료한 뒤 실행 (탭만 닫으면 일시정지로 기록)
SET @minutes = 65;
UPDATE focus_sessions s JOIN session_events e ON e.session_id = s.id
SET e.occurred_at = e.occurred_at - INTERVAL @minutes MINUTE
WHERE s.user_id = @me AND s.status = 'ACTIVE';
UPDATE focus_sessions
SET started_at = started_at - INTERVAL @minutes MINUTE, state_changed_at = state_changed_at - INTERVAL @minutes MINUTE,
    last_seen_at = last_seen_at - INTERVAL @minutes MINUTE
WHERE user_id = @me AND status = 'ACTIVE';

-- [S09] 내공·경지 지정 (경지 상승 직전 995, 삼류 중수 334, 삼류 고수 667, 이류 1000, 일류 3000, 생사경 80000)
SET @power = 995;
UPDATE user_growth
SET inner_power = @power, appearance_code = NULL, version = version + 1,
    realm_code = CASE WHEN @power >= 80000 THEN 'SAENGSAGYEONG' WHEN @power >= 50000 THEN 'HYEONGYEONG'
                      WHEN @power >= 30000 THEN 'HWAGYEONG' WHEN @power >= 15000 THEN 'CHOJEOLJEONG'
                      WHEN @power >= 8000 THEN 'JEOLJEONG' WHEN @power >= 3000 THEN 'ILRYU'
                      WHEN @power >= 1000 THEN 'IRYU' ELSE 'SAMRYU' END
WHERE user_id = @me;

-- [S10] S09 되돌리기: 내공을 원장 합계로 복구
SET @power = (SELECT COALESCE(SUM(amount), 0) FROM inner_power_ledger WHERE user_id = @me);
UPDATE user_growth
SET inner_power = @power, appearance_code = NULL, version = version + 1,
    realm_code = CASE WHEN @power >= 80000 THEN 'SAENGSAGYEONG' WHEN @power >= 50000 THEN 'HYEONGYEONG'
                      WHEN @power >= 30000 THEN 'HWAGYEONG' WHEN @power >= 15000 THEN 'CHOJEOLJEONG'
                      WHEN @power >= 8000 THEN 'JEOLJEONG' WHEN @power >= 3000 THEN 'ILRYU'
                      WHEN @power >= 1000 THEN 'IRYU' ELSE 'SAMRYU' END
WHERE user_id = @me;

-- [S11] 오늘을 절기(대설)로 지정. 오늘이 이미 절기면 변경 없음
INSERT IGNORE INTO solar_terms (term_date, term_code, term_name, source, fetched_at)
VALUES (@today, 'DAESEOL', '대설', 'KASI', '2000-01-01');

-- [S12] S11 되돌리기
DELETE FROM solar_terms WHERE fetched_at = '2000-01-01';

-- [S13] 보상 재판정 대상 만들기: 최근 수련의 끝난 날을 절기로 지정하고 옛 규칙(v1)으로 표시
SET @session = (SELECT session_id FROM session_rewards WHERE user_id = @me AND amount > 0 AND event_code IS NULL
                ORDER BY created_at DESC LIMIT 1);
INSERT IGNORE INTO solar_terms (term_date, term_code, term_name, source, fetched_at)
SELECT DATE(ended_at + INTERVAL 9 HOUR), 'DAESEOL', '대설', 'KASI', '2000-01-01' FROM focus_sessions WHERE id = @session;
UPDATE session_rewards SET rule_version = 'v1' WHERE session_id = @session;

-- [S14] 순공 재계산 대상 만들기: 최근 수련의 순공을 10분 줄이고 옛 계산 버전으로 표시
SET @session = (SELECT id FROM focus_sessions WHERE user_id = @me AND status = 'ENDED' AND focus_seconds > 600
                ORDER BY ended_at DESC LIMIT 1);
UPDATE focus_sessions SET focus_seconds = focus_seconds - 600, calc_version = 0 WHERE id = @session;

-- [S15] 이번 주 일요일에 가입한 회원으로 변경 (주간 퀘스트 후보 32개)
UPDATE users SET created_at = CAST(@today - INTERVAL WEEKDAY(@today) DAY + INTERVAL 6 DAY AS DATETIME(6)) - INTERVAL 9 HOUR
WHERE id = @me;

-- [S16] S15 되돌리기: 가입일을 60일 전으로 변경
UPDATE users SET created_at = @day_from - INTERVAL 60 DAY WHERE id = @me;

-- [S17] 방장 A를 31일 동안 미접속, 멤버 B를 방금 접속으로 변경 (두 계정 모두 방에서 나간 뒤 실행)
UPDATE room_members SET joined_at = LEAST(joined_at, UTC_TIMESTAMP(6) - INTERVAL 31 DAY),
    last_entered_at = IF(user_id = @b, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6) - INTERVAL 31 DAY)
WHERE room_id = @room AND left_at IS NULL;

-- [S18] 91일 지난 방 활동 기록 추가
INSERT INTO room_activity_logs (id, room_id, user_id, type, created_at)
VALUES (UUID(), @room, @a, 'JOINED', UTC_TIMESTAMP(6) - INTERVAL 91 DAY);

-- [S19] 초대 코드 만료
UPDATE study_rooms SET invite_expires_at = UTC_TIMESTAMP(6) - INTERVAL 1 MINUTE WHERE id = @room;

-- [S20] 랭킹 집계 비우기 (다음 정각에 다시 생성)
DELETE FROM ranking_snapshot_runs;

-- [S21] 8일 지난 랭킹 집계 추가
SET @old_slot = CAST(DATE_FORMAT(UTC_TIMESTAMP() - INTERVAL 8 DAY, '%Y-%m-%d %H:00:00') AS DATETIME);
SET @old_day = DATE(@old_slot + INTERVAL 9 HOUR);
INSERT IGNORE INTO ranking_snapshot_runs (hour_slot, captured_at, week_start, member_count)
VALUES (@old_slot, @old_slot, @old_day - INTERVAL WEEKDAY(@old_day) DAY, 0);


-- =====================================================================
-- C. 결과 확인 (읽기 전용)
-- =====================================================================

-- [C01] 계정·소셜 연결·약관·하루 목표·수련 환경
SELECT id, nickname, occupation, sect_code, role, status, withdrawn_at, created_at FROM users WHERE id = @me;
SELECT provider, email, last_login_at FROM social_accounts WHERE user_id = @me;
SELECT terms_type, terms_version, agreed, decided_at FROM user_terms_agreements WHERE user_id = @me ORDER BY decided_at DESC;
SELECT goal_minutes, effective_from FROM user_daily_goals WHERE user_id = @me ORDER BY effective_from DESC;
SELECT training_setup, version FROM user_settings WHERE user_id = @me;

-- [C02] 가장 최근에 가입한 계정과 초기 데이터 (삼류 · 내공 0 · 목표 120분)
SELECT u.id, u.nickname, u.occupation, u.sect_code, g.realm_code, g.inner_power, d.goal_minutes, s.user_id IS NOT NULL AS has_settings
FROM users u
LEFT JOIN user_growth g ON g.user_id = u.id
LEFT JOIN user_daily_goals d ON d.user_id = u.id
LEFT JOIN user_settings s ON s.user_id = u.id
ORDER BY u.created_at DESC LIMIT 1;

-- [C03] 로그인 세션 (유지 기간 2592000초 = 30일)
SELECT session_id, principal_name, max_inactive_interval, FROM_UNIXTIME(expiry_time / 1000) AS expires_at_utc FROM SPRING_SESSION;

-- [C04] 과목·시험·연결
SELECT id, name, color_key, sort_order FROM subjects WHERE user_id = @me ORDER BY sort_order, name LIMIT 50;
SELECT e.id, e.name, e.exam_date, e.deleted_at, GROUP_CONCAT(s.name) AS subjects
FROM exams e LEFT JOIN exam_subjects x ON x.exam_id = e.id LEFT JOIN subjects s ON s.id = x.subject_id
WHERE e.user_id = @me GROUP BY e.id, e.name, e.exam_date, e.deleted_at ORDER BY e.exam_date;

-- [C05] 계획 (어제부터, 한국 시각)
SELECT id, title, starts_at + INTERVAL 9 HOUR AS starts_kst, ends_at + INTERVAL 9 HOUR AS ends_kst, target_minutes,
       color_key, series_id, detached, pushed_by_session_id, deleted_at, version
FROM plans WHERE user_id = @me AND ends_at >= @day_from - INTERVAL 1 DAY ORDER BY starts_at;
SELECT id, title, repeat_type, weekdays, starts_on, ends_on, deleted_at, version FROM plan_series WHERE user_id = @me;

-- [C06] 가장 최근 수련 1건: 결과 · 이벤트 · 구간
SET @session = (SELECT id FROM focus_sessions WHERE user_id = @me ORDER BY round_no DESC LIMIT 1);
SELECT id, round_no, kind, title, place_code, status, current_state, end_reason, client_platform, client_app_version,
       started_at, ended_at, last_seen_at, target_seconds, focus_seconds, away_seconds, unknown_seconds, paused_seconds,
       overflow_seconds, focus_rate, pushed_plan_count, calc_version, note
FROM focus_sessions WHERE id = @session;
SELECT seq, type, source, reason, occurred_at, created_at FROM session_events WHERE session_id = @session ORDER BY seq;
SELECT seq, state, reason, started_at, ended_at, seconds FROM focus_segments WHERE session_id = @session ORDER BY seq;

-- [C07] 최근 보상 판정 · 내공 원장 · 잔액 (ledger_sum과 inner_power가 같아야 정상)
SELECT session_id, status, amount, base_minutes, multiplier, goal_reached, penalized, event_code, event_multiplier,
       reason_code, rule_version, promoted_to_realm
FROM session_rewards WHERE user_id = @me ORDER BY created_at DESC LIMIT 5;
SELECT entry_type, amount, memo, created_at FROM inner_power_ledger WHERE user_id = @me ORDER BY created_at DESC LIMIT 10;
SELECT inner_power, realm_code, appearance_code,
       (SELECT COALESCE(SUM(amount), 0) FROM inner_power_ledger WHERE user_id = @me) AS ledger_sum,
       (SELECT COALESCE(SUM(amount), 0) FROM inner_power_ledger WHERE user_id = @me AND created_at >= @day_from) AS today_power
FROM user_growth WHERE user_id = @me;

-- [C08] 최근 7일 날짜별 순공(분)
WITH RECURSIVE d AS (SELECT @today - INTERVAL 6 DAY AS day UNION ALL SELECT day + INTERVAL 1 DAY FROM d WHERE day < @today)
SELECT d.day, COALESCE(SUM(TIMESTAMPDIFF(SECOND, GREATEST(g.started_at, d.day - INTERVAL 9 HOUR),
                                         LEAST(g.ended_at, d.day + INTERVAL 15 HOUR))) DIV 60, 0) AS focus_minutes
FROM d
LEFT JOIN (SELECT g.started_at, g.ended_at FROM focus_segments g JOIN focus_sessions s ON s.id = g.session_id
           WHERE s.user_id = @me AND s.status = 'ENDED' AND g.state = 'FOCUS') g
  ON g.started_at < d.day + INTERVAL 15 HOUR AND g.ended_at > d.day - INTERVAL 9 HOUR
GROUP BY d.day ORDER BY d.day;

-- [C09] 어제 시간대별 · 과목별 순공(초)
SET @from = @day_from - INTERVAL 1 DAY;
WITH RECURSIVE h AS (SELECT 0 AS hour UNION ALL SELECT hour + 1 FROM h WHERE hour < 23)
SELECT h.hour, SUM(TIMESTAMPDIFF(SECOND, GREATEST(g.started_at, @from + INTERVAL h.hour HOUR),
                                 LEAST(g.ended_at, @from + INTERVAL h.hour + 1 HOUR))) AS focus_seconds
FROM h JOIN focus_segments g ON g.state = 'FOCUS' AND g.started_at < @from + INTERVAL h.hour + 1 HOUR AND g.ended_at > @from + INTERVAL h.hour HOUR
JOIN focus_sessions s ON s.id = g.session_id AND s.user_id = @me AND s.status = 'ENDED'
GROUP BY h.hour ORDER BY h.hour;
SELECT COALESCE(b.name, '과목 없음') AS subject,
       SUM(TIMESTAMPDIFF(SECOND, GREATEST(g.started_at, @from), LEAST(g.ended_at, @day_from))) AS focus_seconds
FROM focus_segments g JOIN focus_sessions s ON s.id = g.session_id AND s.user_id = @me AND s.status = 'ENDED'
LEFT JOIN subjects b ON b.id = s.subject_id
WHERE g.state = 'FOCUS' AND g.started_at < @day_from AND g.ended_at > @from
GROUP BY s.subject_id, b.name ORDER BY focus_seconds DESC;

-- [C10] 퀘스트 수령 기록
SELECT q.period_type, q.period_start, q.quest_code, q.reward, l.amount AS ledger_amount, q.progress, q.claimed_at
FROM quest_claims q LEFT JOIN inner_power_ledger l ON l.quest_claim_id = q.id
WHERE q.user_id = @me ORDER BY q.claimed_at DESC LIMIT 10;

-- [C11] 수련방: 방 · 멤버 · 입장 · 공지 · 답변 · 활동 (다른 방은 @room 변경)
SELECT id, name, category, goal_minutes, capacity, password_hash IS NOT NULL AS locked, host_id, status, invite_code, invite_expires_at, version
FROM study_rooms WHERE id = @room;
SELECT user_id, nickname, status_message, joined_at, last_entered_at, left_at, leave_reason FROM room_members WHERE room_id = @room;
SELECT user_id, joined_at, left_at, leave_reason FROM room_participations WHERE room_id = @room ORDER BY joined_at DESC LIMIT 10;
SELECT id, body, pinned, created_at, deleted_at FROM room_notices WHERE room_id = @room ORDER BY created_at DESC;
SELECT r.body, r.created_at, r.deleted_at FROM room_notice_replies r JOIN room_notices n ON n.id = r.notice_id
WHERE n.room_id = @room ORDER BY r.created_at DESC;
SELECT type, user_id, payload, created_at FROM room_activity_logs WHERE room_id = @room ORDER BY created_at DESC LIMIT 20;

-- [C12] 최근 만든 방 5개
SELECT id, name, category, goal_minutes, capacity, password_hash IS NOT NULL AS locked, status, created_at FROM study_rooms ORDER BY created_at DESC LIMIT 5;

-- [C13] 랭킹: 집계 목록 · 순위 계산 대조 (두 번째 결과는 0건이 정상)
SELECT hour_slot, captured_at, week_start, member_count FROM ranking_snapshot_runs ORDER BY hour_slot DESC;
SELECT * FROM (SELECT hour_slot, period_type, user_id, ranking, score,
                      RANK() OVER (PARTITION BY hour_slot, period_type ORDER BY score DESC) AS expected_rank
               FROM ranking_snapshots) r
WHERE ranking <> expected_rank;

-- [C14] 탈퇴 계정 정리 후 남은 데이터 (모두 0이 정상, 확인 후 dev_seed_100.sql 다시 실행)
SELECT 'users' AS tbl, COUNT(*) AS cnt FROM users WHERE id = @me
UNION ALL SELECT 'social_accounts', COUNT(*) FROM social_accounts WHERE user_id = @me
UNION ALL SELECT 'user_terms_agreements', COUNT(*) FROM user_terms_agreements WHERE user_id = @me
UNION ALL SELECT 'user_settings', COUNT(*) FROM user_settings WHERE user_id = @me
UNION ALL SELECT 'user_daily_goals', COUNT(*) FROM user_daily_goals WHERE user_id = @me
UNION ALL SELECT 'subjects', COUNT(*) FROM subjects WHERE user_id = @me
UNION ALL SELECT 'exams', COUNT(*) FROM exams WHERE user_id = @me
UNION ALL SELECT 'plans', COUNT(*) FROM plans WHERE user_id = @me
UNION ALL SELECT 'plan_series', COUNT(*) FROM plan_series WHERE user_id = @me
UNION ALL SELECT 'focus_sessions', COUNT(*) FROM focus_sessions WHERE user_id = @me
UNION ALL SELECT 'session_rewards', COUNT(*) FROM session_rewards WHERE user_id = @me
UNION ALL SELECT 'inner_power_ledger', COUNT(*) FROM inner_power_ledger WHERE user_id = @me
UNION ALL SELECT 'quest_claims', COUNT(*) FROM quest_claims WHERE user_id = @me
UNION ALL SELECT 'user_growth', COUNT(*) FROM user_growth WHERE user_id = @me
UNION ALL SELECT 'room_members', COUNT(*) FROM room_members WHERE user_id = @me
UNION ALL SELECT 'room_participations', COUNT(*) FROM room_participations WHERE user_id = @me;

-- [C15] 스키마 이력 · 예약 작업 실행 시각 · 절기 날짜
SELECT version, description, success FROM flyway_schema_history ORDER BY installed_rank DESC;
SELECT name, locked_at, lock_until FROM shedlock ORDER BY locked_at DESC;
SELECT term_date, term_name, source FROM solar_terms ORDER BY term_date;
