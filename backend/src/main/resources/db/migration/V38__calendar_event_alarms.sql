-- 알림을 허용한 기기의 푸시 주소. 같은 기기에서 다른 계정으로 로그인하면 소유자를 바꾼다.
CREATE TABLE push_subscriptions (
    endpoint_hash  CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    user_id        CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    endpoint       VARCHAR(2048) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    p256dh         VARCHAR(100) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    auth           VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    created_at     DATETIME(6) NOT NULL,
    CONSTRAINT pk_push_subscriptions PRIMARY KEY (endpoint_hash),
    CONSTRAINT fk_push_subscriptions_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin COMMENT='일정 알림을 받을 기기';
CREATE INDEX ix_push_subscriptions_user ON push_subscriptions (user_id, created_at);

-- 시작 시각을 바꾸면 비워서 다시 알린다.
ALTER TABLE calendar_events ADD COLUMN alarm_sent_at DATETIME(6) AFTER alarm;
CREATE INDEX ix_calendar_events_alarm ON calendar_events (alarm, starts_at);

-- 달력이 생긴 뒤 예전 일정표에서 추가한 계획을 마저 옮긴다. 달력에서 지운 일정은 되살리지 않는다.
INSERT INTO calendar_events (id, user_id, title, color_key, all_day, starts_at, ends_at, created_at, updated_at)
SELECT p.id, p.user_id, p.title, p.color_key, false, p.starts_at, p.ends_at, p.created_at, p.updated_at
FROM plans p
WHERE p.deleted_at IS NULL
  AND p.created_at > (SELECT h.installed_on FROM flyway_schema_history h WHERE h.version = '37')
  AND NOT EXISTS (SELECT 1 FROM calendar_events e WHERE e.id = p.id);
