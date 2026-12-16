# V21__quest_period_indexes.sql · FC-QT-100-004

[원본](../../../backend/src/main/resources/db/migration/V21__quest_period_indexes.sql) · [작업 기록](../README.md)

회원과 종료일 또는 입장일의 범위 검색을 지원한다. 종료일 기준 주간·일일 진행 지표 23개 계산에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```sql
-- 추가 · 회원과 종료일 또는 입장일의 범위 검색을 지원한다
CREATE INDEX ix_focus_sessions_user_end ON focus_sessions (user_id, status, ended_at);
CREATE INDEX ix_room_participations_user_join ON room_participations (user_id, joined_at);
```
