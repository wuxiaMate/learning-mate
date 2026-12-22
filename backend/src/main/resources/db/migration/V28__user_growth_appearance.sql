-- 회원이 고른 인물 외형. 값 목록은 경지(realm_code)와 같다.
-- NULL이면 현재 경지의 외형을 따라가므로 경지가 오를 때 외형도 함께 바뀐다.
ALTER TABLE user_growth
    ADD COLUMN appearance_code VARCHAR(20) NULL AFTER realm_code,
    ADD CONSTRAINT ck_user_growth_appearance_code CHECK (appearance_code IN (
        'SAMRYU', 'IRYU', 'ILRYU', 'JEOLJEONG', 'CHOJEOLJEONG', 'HWAGYEONG', 'HYEONGYEONG', 'SAENGSAGYEONG'));
