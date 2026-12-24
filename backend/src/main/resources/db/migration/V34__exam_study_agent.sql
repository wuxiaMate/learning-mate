-- 학습 에이전트에서 추가한 시험인지. 학습 에이전트와 자료실은 이 시험만 보여 준다.
-- 이전에 추가한 시험은 추가한 곳을 알 수 없어 모두 과목 관리에서 추가한 시험(FALSE)으로 둔다.
ALTER TABLE exams ADD COLUMN study_agent BOOLEAN NOT NULL DEFAULT FALSE AFTER exam_date;
