-- Spring Session JDBC는 속성 테이블 이름에 _ATTRIBUTES를 붙인다.
-- MySQL의 대소문자 구분 설정에 관계없이 적용되도록 중간 이름을 거친다.
RENAME TABLE
    spring_session TO session_migration_v2,
    spring_session_attributes TO session_attributes_migration_v2,
    session_migration_v2 TO SPRING_SESSION,
    session_attributes_migration_v2 TO SPRING_SESSION_ATTRIBUTES;
