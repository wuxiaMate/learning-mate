CREATE TABLE quest_claims (
    id              CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    user_id         CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    period_type     VARCHAR(10)  NOT NULL,
    period_start    DATE         NOT NULL,
    quest_code      VARCHAR(30)  NOT NULL,
    catalog_version VARCHAR(30)  NOT NULL,
    reward          INT          NOT NULL,
    progress        JSON         NOT NULL,
    claimed_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_quest_claims PRIMARY KEY (id),
    CONSTRAINT fk_quest_claims_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT uk_quest_claims_once UNIQUE (user_id, period_type, period_start, quest_code),
    CONSTRAINT ck_quest_claims_period CHECK (period_type IN ('DAILY', 'WEEKLY')),
    CONSTRAINT ck_quest_claims_monday CHECK (period_type <> 'WEEKLY' OR WEEKDAY(period_start) = 0),
    CONSTRAINT ck_quest_claims_reward CHECK (reward > 0)
) ENGINE=InnoDB;

ALTER TABLE inner_power_ledger
    DROP CHECK ck_inner_power_ledger_entry_type,
    MODIFY session_reward_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NULL,
    ADD COLUMN quest_claim_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin AFTER session_reward_id,
    ADD CONSTRAINT fk_inner_power_ledger_quest FOREIGN KEY (quest_claim_id)
        REFERENCES quest_claims (id) ON DELETE RESTRICT,
    ADD CONSTRAINT uk_inner_power_ledger_quest_once UNIQUE (quest_claim_id),
    ADD CONSTRAINT ck_inner_power_ledger_entry_type
        CHECK (entry_type IN ('SESSION_REWARD', 'REWARD_ADJUST', 'QUEST_REWARD')),
    ADD CONSTRAINT ck_inner_power_ledger_source CHECK (
        (entry_type IN ('SESSION_REWARD', 'REWARD_ADJUST') AND session_reward_id IS NOT NULL AND quest_claim_id IS NULL)
        OR (entry_type = 'QUEST_REWARD' AND quest_claim_id IS NOT NULL AND session_reward_id IS NULL AND amount > 0)
    );
