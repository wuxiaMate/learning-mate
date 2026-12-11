# V5__scheduler_lock.sql

인스턴스 간 예약 작업 잠금에 필요한 shedlock 테이블을 만든다. [원본 파일](../../../backend/src/main/resources/db/migration/V5__scheduler_lock.sql)

```sql
-- 추가
CREATE TABLE shedlock (
    name        VARCHAR(64)  NOT NULL,
    lock_until  TIMESTAMP(3) NOT NULL,
    locked_at   TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    locked_by   VARCHAR(255) NOT NULL,
    PRIMARY KEY (name)
) ENGINE = InnoDB;
```
