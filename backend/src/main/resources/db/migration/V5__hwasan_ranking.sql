CREATE TABLE ranking_snapshot_runs (
    hour_slot     DATETIME    NOT NULL,
    captured_at   DATETIME(6) NOT NULL,
    week_start    DATE        NOT NULL,
    member_count  INT         NOT NULL,
    CONSTRAINT pk_ranking_snapshot_runs PRIMARY KEY (hour_slot),
    CONSTRAINT ck_ranking_run_week CHECK (WEEKDAY(week_start) = 0),
    CONSTRAINT ck_ranking_run_members CHECK (member_count >= 0),
    INDEX ix_ranking_run_week (week_start, hour_slot),
    INDEX ix_ranking_run_captured_at (captured_at)
) ENGINE=InnoDB;

CREATE TABLE ranking_snapshots (
    hour_slot          DATETIME    NOT NULL,
    period_type        VARCHAR(10) NOT NULL,
    user_id            CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    display_position   INT         NOT NULL,
    ranking            INT         NOT NULL,
    score              BIGINT      NOT NULL,
    total_inner_power  BIGINT      NOT NULL,
    realm_code         VARCHAR(20) NOT NULL,
    week_focus_seconds BIGINT      NOT NULL,
    CONSTRAINT pk_ranking_snapshots PRIMARY KEY (hour_slot, period_type, user_id),
    CONSTRAINT fk_ranking_snapshots_run FOREIGN KEY (hour_slot)
        REFERENCES ranking_snapshot_runs (hour_slot) ON DELETE CASCADE,
    CONSTRAINT fk_ranking_snapshots_user FOREIGN KEY (user_id)
        REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT uk_ranking_snapshots_position UNIQUE (hour_slot, period_type, display_position),
    CONSTRAINT ck_ranking_snapshots_period CHECK (period_type IN ('TOTAL', 'WEEK')),
    CONSTRAINT ck_ranking_snapshots_values CHECK (
        ranking >= 1 AND display_position >= ranking AND score > 0
        AND total_inner_power >= 0 AND week_focus_seconds >= 0
    )
) ENGINE=InnoDB;
