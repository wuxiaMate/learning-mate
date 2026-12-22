-- =====================================================================
-- 부정 의심 수련 확인 (MySQL 8.4, 읽기 전용)
-- =====================================================================
-- 하루 내공 상한은 없음. 아래 결과는 확인할 후보이며 부정으로 확정하는 근거가 아님
-- 날짜는 한국 시간 기준, 최근 30일 대상
--
-- 실행 (저장소 루트, PowerShell)
--   docker compose cp docs/SQL/suspicious_sessions.sql mysql:/tmp/suspicious_sessions.sql
--   docker compose exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -t --default-character-set=utf8mb4 -u"$MYSQL_USER" "$MYSQL_DATABASE" < /tmp/suspicious_sessions.sql'
-- ---------------------------------------------------------------------
SET @since = UTC_TIMESTAMP(6) - INTERVAL 30 DAY;

-- 1. 하루 순공 16시간 초과
SELECT '1. 하루 16시간 초과' AS check_name, u.nickname, s.user_id,
       DATE(CONVERT_TZ(g.started_at, '+00:00', '+09:00')) AS day, ROUND(SUM(g.seconds) / 3600, 1) AS focus_hours
FROM focus_segments g
JOIN focus_sessions s ON s.id = g.session_id AND s.status = 'ENDED'
JOIN users u ON u.id = s.user_id
WHERE g.state = 'FOCUS' AND g.started_at >= @since
GROUP BY u.nickname, s.user_id, day
HAVING SUM(g.seconds) > 16 * 3600
ORDER BY focus_hours DESC;

-- 2. 시작 시각을 5분 넘게 앞당겨 보낸 수련 (서버가 받은 시각과 비교)
SELECT '2. 시작 시각 앞당김' AS check_name, u.nickname, s.id AS session_id, s.started_at, s.created_at,
       TIMESTAMPDIFF(MINUTE, s.started_at, s.created_at) AS backdated_minutes, r.amount AS inner_power
FROM focus_sessions s
JOIN users u ON u.id = s.user_id
LEFT JOIN session_rewards r ON r.session_id = s.id
WHERE s.created_at >= @since AND s.started_at < s.created_at - INTERVAL 5 MINUTE
ORDER BY backdated_minutes DESC
LIMIT 100;

-- 3. 같은 사용자의 시간이 겹치는 수련
SELECT '3. 수련 시간 겹침' AS check_name, u.nickname, a.id AS session_id, b.id AS overlapped_id,
       a.started_at, a.ended_at, b.started_at AS other_started_at, b.ended_at AS other_ended_at
FROM focus_sessions a
JOIN focus_sessions b ON b.user_id = a.user_id AND b.round_no > a.round_no
    AND b.started_at < a.ended_at AND b.ended_at > a.started_at
JOIN users u ON u.id = a.user_id
WHERE a.status = 'ENDED' AND b.status = 'ENDED' AND a.started_at >= @since
ORDER BY a.started_at DESC
LIMIT 100;

-- 4. 3시간 넘게 집중하는 동안 멈춤·자리 비움·AI 판정이 한 번도 없는 수련
SELECT '4. 판정 없는 긴 수련' AS check_name, u.nickname, s.id AS session_id, s.started_at,
       ROUND(s.focus_seconds / 3600, 1) AS focus_hours, r.amount AS inner_power
FROM focus_sessions s
JOIN users u ON u.id = s.user_id
LEFT JOIN session_rewards r ON r.session_id = s.id
WHERE s.status = 'ENDED' AND s.started_at >= @since AND s.focus_seconds >= 3 * 3600
  AND NOT EXISTS (SELECT 1 FROM session_events e
                  WHERE e.session_id = s.id AND (e.source = 'AI' OR e.type IN ('PAUSE', 'AWAY', 'UNKNOWN')))
ORDER BY s.focus_seconds DESC
LIMIT 100;

-- 5. AI가 멈춘 뒤 5초 안에 사용자가 직접 이어 간 횟수가 많은 수련 (판정 무시 의심)
SELECT '5. AI 판정 무시' AS check_name, u.nickname, x.session_id, COUNT(*) AS overrides
FROM (SELECT e.session_id, e.type, e.source, e.occurred_at,
             LAG(e.source) OVER w AS previous_source, LAG(e.type) OVER w AS previous_type,
             LAG(e.occurred_at) OVER w AS previous_at
      FROM session_events e
      WHERE e.occurred_at >= @since
      WINDOW w AS (PARTITION BY e.session_id ORDER BY e.seq)) x
JOIN focus_sessions s ON s.id = x.session_id
JOIN users u ON u.id = s.user_id
WHERE x.type = 'FOCUS' AND x.source = 'USER' AND x.previous_source = 'AI' AND x.previous_type <> 'FOCUS'
  AND x.occurred_at < x.previous_at + INTERVAL 5 SECOND
GROUP BY u.nickname, x.session_id
HAVING COUNT(*) >= 5
ORDER BY overrides DESC;

-- 6. 하루 내공 상위 20건 (수련·퀘스트·재판정 구분)
SELECT '6. 하루 내공 상위' AS check_name, u.nickname, DATE(CONVERT_TZ(l.created_at, '+00:00', '+09:00')) AS day,
       SUM(l.amount) AS inner_power,
       SUM(IF(l.entry_type = 'SESSION_REWARD', l.amount, 0)) AS from_sessions,
       SUM(IF(l.entry_type = 'QUEST_REWARD', l.amount, 0)) AS from_quests,
       SUM(IF(l.entry_type = 'REWARD_ADJUST', l.amount, 0)) AS from_adjustments
FROM inner_power_ledger l
JOIN users u ON u.id = l.user_id
WHERE l.created_at >= @since
GROUP BY u.nickname, l.user_id, day
ORDER BY inner_power DESC
LIMIT 20;

-- ---------------------------------------------------------------------
-- 한 수련의 이벤트 출처와 내용 확인: 아래 ID를 바꿔 실행
-- ---------------------------------------------------------------------
SET @session_id = '00000000-0000-0000-0000-000000000000';
SELECT seq, type, source, reason, occurred_at, created_at,
       TIMESTAMPDIFF(SECOND, occurred_at, created_at) AS received_after_seconds
FROM session_events
WHERE session_id = @session_id
ORDER BY seq;
