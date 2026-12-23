-- 추가 학습자료를 개념집(CONCEPT)과 문제지(QUESTIONS)로 나눈다.
-- 문제지는 문제은행이 바뀌어도 그대로 다시 받도록 뽑은 문제를 steps에 함께 저장하고, question은 비운다.
ALTER TABLE study_extras
    ADD COLUMN kind VARCHAR(10) NOT NULL DEFAULT 'CONCEPT' AFTER unit_key,
    ADD COLUMN level VARCHAR(10) AFTER kind,
    ADD CHECK (kind IN ('CONCEPT','QUESTIONS')),
    ADD CHECK (level IN ('easy','normal','hard'));
