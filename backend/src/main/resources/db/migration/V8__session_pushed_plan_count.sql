ALTER TABLE focus_sessions
    ADD COLUMN pushed_plan_count INT NOT NULL DEFAULT 0,
    ADD CONSTRAINT ck_focus_sessions_pushed_plan_count CHECK (pushed_plan_count >= 0);
