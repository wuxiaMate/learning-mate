# V6__session_pushed_plan_count.sql

기존 수련은 0을 기본값으로 사용하고 신규 출관의 계획 이동 건수를 저장한다. [원본 파일](../../../backend/src/main/resources/db/migration/V6__session_pushed_plan_count.sql)

```sql
-- 추가
ALTER TABLE focus_sessions
    ADD COLUMN pushed_plan_count INT NOT NULL DEFAULT 0,
    ADD CONSTRAINT ck_focus_sessions_pushed_plan_count CHECK (pushed_plan_count >= 0);
```
