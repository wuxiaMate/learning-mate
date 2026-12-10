ALTER TABLE session_rewards
    DROP CHECK ck_session_rewards_reason_code,
    ADD CONSTRAINT ck_session_rewards_reason
        CHECK (reason_code IN ('BELOW_MIN_FOCUS', 'BELOW_MIN_REWARD', 'SESSION_DISCARDED')),
    ADD COLUMN promoted_to_realm VARCHAR(20),
    ADD CONSTRAINT ck_session_rewards_promoted_realm
        CHECK (promoted_to_realm IS NULL OR (status = 'GRANTED' AND promoted_to_realm IN (
            'IRYU', 'ILRYU', 'JEOLJEONG', 'CHOJEOLJEONG', 'HWAGYEONG', 'HYEONGYEONG', 'SAENGSAGYEONG'
        )));
