-- 수련록 달력의 일반 일정. 수련 계획(plans)과 달리 서로 겹칠 수 있고 종일·여러 날 일정을 담는다.
CREATE TABLE calendar_event_series (
    id           CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    user_id      CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    repeat_type  VARCHAR(10) NOT NULL,
    weekdays     JSON,
    ends_on      DATE        NOT NULL,
    created_at   DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at   DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_calendar_event_series PRIMARY KEY (id),
    CONSTRAINT fk_calendar_event_series_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT ck_calendar_event_series_type CHECK (repeat_type IN ('DAILY', 'WEEKLY', 'MONTHLY')),
    -- 매주 반복에만 요일(1=월 … 7=일) 존재
    CONSTRAINT ck_calendar_event_series_weekdays CHECK ((repeat_type = 'WEEKLY') = (weekdays IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin COMMENT='반복 일정 규칙';

-- 반복 일정은 종료일까지 날짜마다 한 행을 만든다. 종일 일정은 한국 시간 0시부터 마지막 날 다음 0시까지로 저장한다.
CREATE TABLE calendar_events (
    id               CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    user_id          CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    series_id        CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    occurrence_date  DATE,
    detached         BOOLEAN      NOT NULL DEFAULT false,
    title            VARCHAR(100) NOT NULL,
    color_key        VARCHAR(10)  NOT NULL,
    all_day          BOOLEAN      NOT NULL,
    starts_at        DATETIME(6)  NOT NULL,
    ends_at          DATETIME(6)  NOT NULL,
    alarm            BOOLEAN      NOT NULL DEFAULT false,
    version          INT          NOT NULL DEFAULT 0,
    created_at       DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at       DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_calendar_events PRIMARY KEY (id),
    CONSTRAINT fk_calendar_events_user   FOREIGN KEY (user_id)   REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT fk_calendar_events_series FOREIGN KEY (series_id) REFERENCES calendar_event_series (id),
    CONSTRAINT ck_calendar_events_color_key CHECK (color_key IN ('RED', 'ORANGE', 'YELLOW', 'GREEN', 'BLUE', 'NAVY', 'PURPLE', 'BLACK')),
    CONSTRAINT ck_calendar_events_booleans CHECK (detached IN (0, 1) AND all_day IN (0, 1) AND alarm IN (0, 1)),
    CONSTRAINT ck_calendar_events_time_range CHECK (ends_at > starts_at),
    -- 종일 일정은 기준 시각이 없어 10분 전 알람을 켤 수 없음
    CONSTRAINT ck_calendar_events_alarm CHECK (all_day = 0 OR alarm = 0),
    CONSTRAINT ck_calendar_events_occurrence CHECK ((series_id IS NULL) = (occurrence_date IS NULL)),
    CONSTRAINT uk_calendar_events_occurrence UNIQUE (series_id, occurrence_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin COMMENT='수련록 달력의 일정';
CREATE INDEX ix_calendar_events_user_range ON calendar_events (user_id, starts_at, ends_at);

-- 기존 계획을 같은 ID로 옮긴다. 원본은 지우지 않는다. 삭제한 계획은 옮기지 않고, 끝낸 반복에 남은 계획은 단일 일정으로 옮긴다.
INSERT INTO calendar_event_series (id, user_id, repeat_type, weekdays, ends_on, created_at, updated_at)
SELECT r.id, r.user_id, r.repeat_type, r.weekdays, r.ends_on, r.created_at, r.updated_at
FROM plan_series r
WHERE r.deleted_at IS NULL
  AND EXISTS (SELECT 1 FROM plans p WHERE p.series_id = r.id AND p.deleted_at IS NULL);

INSERT INTO calendar_events (id, user_id, series_id, occurrence_date, detached, title, color_key, all_day,
                             starts_at, ends_at, created_at, updated_at)
SELECT p.id, p.user_id, s.id, IF(s.id IS NULL, NULL, p.occurrence_date), IF(s.id IS NULL, false, p.detached),
       p.title, p.color_key, false, p.starts_at, p.ends_at, p.created_at, p.updated_at
FROM plans p
LEFT JOIN calendar_event_series s ON s.id = p.series_id
WHERE p.deleted_at IS NULL;
