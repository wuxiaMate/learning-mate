-- MySQL BOOLEAN은 TINYINT의 별칭이므로 플래그의 허용 값을 명시한다.
ALTER TABLE user_terms_agreements
    ADD CONSTRAINT ck_user_terms_agreements_agreed_boolean CHECK (agreed IN (0, 1));

ALTER TABLE plans
    ADD CONSTRAINT ck_plans_detached_boolean CHECK (detached IN (0, 1));

ALTER TABLE session_rewards
    ADD CONSTRAINT ck_session_rewards_goal_boolean CHECK (goal_reached IN (0, 1)),
    ADD CONSTRAINT ck_session_rewards_penalized_boolean CHECK (penalized IN (0, 1));
