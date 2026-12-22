-- 가입할 때 고르는 직업. 값 목록은 앱의 Occupation enum과 같다.
-- 이전에 가입한 회원은 NULL로 두고 다음 접속 때 한 번 입력받는다.
ALTER TABLE users
    ADD COLUMN occupation VARCHAR(20) NULL AFTER sect_code,
    ADD CONSTRAINT ck_users_occupation CHECK (occupation IN (
        'UNIVERSITY_STUDENT', 'EMPLOYEE', 'JOB_SEEKER',
        'SECONDARY_STUDENT', 'GRADUATE_STUDENT', 'EXAM_RETAKER', 'CIVIL_EXAM_PREP',
        'CAREER_CHANGER', 'PUBLIC_OFFICIAL', 'PROFESSIONAL', 'SELF_EMPLOYED', 'FREELANCER',
        'SOLDIER', 'HOMEMAKER', 'OTHER'));
