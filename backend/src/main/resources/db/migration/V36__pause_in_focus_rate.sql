-- 집중률 분모에 일시정지 시간 포함. 이미 끝난 수련은 이전 식을 유지해 받은 내공과 집중률이 어긋나지 않게 한다.
-- 진행 중인 수련과 앞으로 시작하는 수련은 새 식을 사용한다.
ALTER TABLE focus_sessions
    ADD COLUMN pause_in_rate BOOLEAN NOT NULL DEFAULT FALSE AFTER overflow_seconds;

UPDATE focus_sessions SET pause_in_rate = TRUE WHERE status = 'ACTIVE';

-- 집중률(%) = 순공 × 100 ÷ (순공 + 이탈 + 판정 불가 + 일시정지), 내림, DB 계산
ALTER TABLE focus_sessions
    ALTER COLUMN pause_in_rate SET DEFAULT TRUE,
    MODIFY COLUMN focus_rate SMALLINT GENERATED ALWAYS AS (
        CASE WHEN focus_seconds + away_seconds + unknown_seconds + IF(pause_in_rate, paused_seconds, 0) > 0
             THEN (focus_seconds * 100)
                  DIV (focus_seconds + away_seconds + unknown_seconds + IF(pause_in_rate, paused_seconds, 0))
        END
    ) STORED;
