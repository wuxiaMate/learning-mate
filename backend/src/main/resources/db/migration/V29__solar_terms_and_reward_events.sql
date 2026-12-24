-- 24절기 날짜 (한국 날짜). KASI: 한국천문연구원 특일 정보, CALC: 태양 황경 계산값
CREATE TABLE solar_terms (
    term_date   DATE         NOT NULL,
    term_code   VARCHAR(20)  NOT NULL,
    term_name   VARCHAR(4)   NOT NULL,
    source      VARCHAR(10)  NOT NULL,
    fetched_at  DATETIME(6)  NOT NULL,
    CONSTRAINT pk_solar_terms PRIMARY KEY (term_date),
    CONSTRAINT ck_solar_terms_code CHECK (term_code IN (
        'IPCHUN', 'USU', 'GYEONGCHIP', 'CHUNBUN', 'CHEONGMYEONG', 'GOGU', 'IPHA', 'SOMAN', 'MANGJONG', 'HAJI', 'SOSEO', 'DAESEO',
        'IPCHU', 'CHEOSEO', 'BAEKRO', 'CHUBUN', 'HALLO', 'SANGGANG', 'IPDONG', 'SOSEOL', 'DAESEOL', 'DONGJI', 'SOHAN', 'DAEHAN'
    )),
    CONSTRAINT ck_solar_terms_source CHECK (source IN ('KASI', 'CALC'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin COMMENT='24절기 날짜';

-- 보상 규칙 v2: 수련이 끝난 날이 절기면 multiplier에 event_multiplier를 곱한 값 저장
ALTER TABLE session_rewards
    ADD COLUMN event_code VARCHAR(20) AFTER penalized,
    ADD COLUMN event_multiplier NUMERIC(3,2) NOT NULL DEFAULT 1.00 AFTER event_code,
    ADD CONSTRAINT ck_session_rewards_event_code CHECK (event_code IS NULL OR event_code IN (
        'IPCHUN', 'USU', 'GYEONGCHIP', 'CHUNBUN', 'CHEONGMYEONG', 'GOGU', 'IPHA', 'SOMAN', 'MANGJONG', 'HAJI', 'SOSEO', 'DAESEO',
        'IPCHU', 'CHEOSEO', 'BAEKRO', 'CHUBUN', 'HALLO', 'SANGGANG', 'IPDONG', 'SOSEOL', 'DAESEOL', 'DONGJI', 'SOHAN', 'DAEHAN'
    )),
    ADD CONSTRAINT ck_session_rewards_event_multiplier CHECK ((event_code IS NULL) = (event_multiplier = 1.00));

-- 옛 규칙·옛 계산 버전만 골라 재판정·재계산할 때 사용
CREATE INDEX ix_session_rewards_rule_version ON session_rewards (rule_version, id);
CREATE INDEX ix_focus_sessions_calc_version ON focus_sessions (status, calc_version, id);
