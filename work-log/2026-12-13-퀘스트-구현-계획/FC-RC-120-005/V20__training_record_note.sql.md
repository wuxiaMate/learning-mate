# V20__training_record_note.sql · FC-RC-120-005

[원본](../../../backend/src/main/resources/db/migration/V20__training_record_note.sql) · [작업 기록](../README.md)

기존 행을 NULL로 유지하는 메모 열을 추가한다. 수련록 메모 작성·변경·삭제 지원에 사용한다.

## 핵심 구현

```sql
-- 추가 · 기존 행을 NULL로 유지하는 메모 열을 추가한다
ALTER TABLE focus_sessions ADD COLUMN note TEXT NULL;
```
