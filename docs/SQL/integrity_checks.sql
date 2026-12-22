-- =====================================================================
-- 정합성 점검 (MySQL 8.4, 읽기 전용)
-- =====================================================================
-- 하루 한 번 또는 문의가 왔을 때 실행. 모든 조회가 0건이어야 정상
--
-- 실행 (저장소 루트, PowerShell)
--   docker compose cp docs/SQL/integrity_checks.sql mysql:/tmp/integrity_checks.sql
--   docker compose exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -t --default-character-set=utf8mb4 -u"$MYSQL_USER" "$MYSQL_DATABASE" < /tmp/integrity_checks.sql'
--
-- 문제가 나왔을 때
--   1번: 원장이 기준. user_growth.inner_power를 원장 합계로 맞춤
--   3번: 출관 응답을 다시 요청하면 보상 판정이 만들어짐
--   4번: 아래 '재계산 대상 지정'으로 calc_version을 0으로 바꾸면 다음 새벽 작업이 다시 계산
-- ---------------------------------------------------------------------

-- 1. 내공 잔액 ≠ 원장 합계
SELECT '1. 잔액 ≠ 원장' AS check_name, g.user_id, g.inner_power, COALESCE(SUM(l.amount), 0) AS ledger_sum
FROM user_growth g
LEFT JOIN inner_power_ledger l ON l.user_id = g.user_id
GROUP BY g.user_id, g.inner_power
HAVING g.inner_power <> COALESCE(SUM(l.amount), 0);

-- 2. 자동 종료 작업이 놓친 진행 중 수련 (1시간 넘게 연락 없음 또는 일시정지)
SELECT '2. 자동 종료 누락' AS check_name, id, user_id, current_state, state_changed_at, last_seen_at
FROM focus_sessions
WHERE status = 'ACTIVE'
  AND (last_seen_at < UTC_TIMESTAMP(6) - INTERVAL 65 MINUTE
       OR (current_state = 'PAUSED' AND state_changed_at < UTC_TIMESTAMP(6) - INTERVAL 65 MINUTE));

-- 3. 종료됐는데 보상 판정이 없는 수련
SELECT '3. 보상 판정 없음' AS check_name, s.id, s.user_id, s.ended_at
FROM focus_sessions s
LEFT JOIN session_rewards r ON r.session_id = s.id
WHERE s.status = 'ENDED' AND r.id IS NULL;

-- 4. 수련 순공 ≠ 집중 구간 합
SELECT '4. 순공 ≠ 구간 합' AS check_name, s.id, s.focus_seconds, COALESCE(SUM(g.seconds), 0) AS segment_focus
FROM focus_sessions s
LEFT JOIN focus_segments g ON g.session_id = s.id AND g.state = 'FOCUS'
WHERE s.status = 'ENDED'
GROUP BY s.id, s.focus_seconds
HAVING s.focus_seconds <> COALESCE(SUM(g.seconds), 0);

-- 5. 출관 판정 금액 ≠ 그 판정에 걸린 원장 합계 (재판정 차액 포함)
SELECT '5. 판정 ≠ 원장' AS check_name, r.id, r.session_id, r.amount, COALESCE(SUM(l.amount), 0) AS ledger_sum
FROM session_rewards r
LEFT JOIN inner_power_ledger l ON l.session_reward_id = r.id
GROUP BY r.id, r.session_id, r.amount
HAVING r.amount <> COALESCE(SUM(l.amount), 0);

-- 6. 퀘스트 보상 금액 ≠ 원장
SELECT '6. 퀘스트 ≠ 원장' AS check_name, q.id, q.user_id, q.reward, l.amount
FROM quest_claims q
LEFT JOIN inner_power_ledger l ON l.quest_claim_id = q.id
WHERE l.id IS NULL OR l.amount <> q.reward;

-- 7. 닫힌 방에 아직 접속해 있는 사람
SELECT '7. 닫힌 방 접속' AS check_name, p.id, p.room_id, p.user_id
FROM room_participations p
JOIN study_rooms r ON r.id = p.room_id
WHERE p.left_at IS NULL AND r.status = 'CLOSED';

-- 8. 멤버가 아닌데 방에 접속해 있는 사람
SELECT '8. 비멤버 접속' AS check_name, p.id, p.room_id, p.user_id
FROM room_participations p
JOIN room_members m ON m.id = p.member_id
WHERE p.left_at IS NULL AND m.left_at IS NOT NULL;

-- 9. 정원보다 멤버가 많은 방
SELECT '9. 정원 초과' AS check_name, r.id, r.capacity, COUNT(m.id) AS members
FROM study_rooms r
JOIN room_members m ON m.room_id = r.id AND m.left_at IS NULL
GROUP BY r.id, r.capacity
HAVING COUNT(m.id) > r.capacity;

-- ---------------------------------------------------------------------
-- 특정 앱 버전 확인: 버전별 수련 수와 평균 집중률 (0건 기준 아님)
-- ---------------------------------------------------------------------
SELECT client_app_version, calc_version, COUNT(*) AS sessions, ROUND(AVG(focus_rate), 1) AS avg_focus_rate,
       MIN(started_at) AS first_started, MAX(started_at) AS last_started
FROM focus_sessions
WHERE status = 'ENDED'
GROUP BY client_app_version, calc_version
ORDER BY last_started DESC;

-- 재계산 대상 지정 (필요할 때만 주석을 풀어 실행)
--   매일 오전 4시 30분 작업이 calc_version이 현재와 다른 수련을 다시 계산하고 보상 차액을 REWARD_ADJUST로 기록
-- UPDATE focus_sessions SET calc_version = 0 WHERE status = 'ENDED' AND client_app_version = '확인한 버전';
