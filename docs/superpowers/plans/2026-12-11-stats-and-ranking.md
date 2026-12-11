# 통계·랭킹 백엔드 개발 계획

**목표** — 구현 중인 수련 기능과 병행해 순공 통계와 화산파 랭킹 API를 먼저 개발하고, 출관 기능이 연결되면 실제 기록으로 검증한다.

**설계** — 순공 API는 `ENDED` 세션의 `FOCUS` 구간과 하루 목표 이력을 조회한다. 랭킹 API는 매시 저장한 화산파 스냅숏을 조회한다. API 개발 중에는 Flyway가 적용된 MySQL 테스트 DB에 종료 세션·구간·원장 데이터를 넣어 각 경로를 검증한다.

**기술** — Java 21, Spring Boot, MyBatis, MySQL 8.4, Flyway. 기존 `@LoginUser`, `ApiResponse`, `AppTime`, UTC `Instant` 매핑을 재사용한다.

**기준** — [기능명세서 v1.2 `기능명세서_통계·랭킹` 5~13행, `기능명세서_공통` 10행](<../../project plan/LearningMate_기능명세서_v1.2.xlsx>), [ERD v0.7](../../backend/00-erd.md), [수련 이벤트·출관 설계](../../backend/02-focus-session.md), [V5 SQL 초안](../../backend/sql/V5__additional_features.draft.sql). 화면 범위와 랭킹 인원은 최신 기능명세서를 적용한다.

## 명세와 현재 코드

| 기능 ID | 구현 범위 | 현재 상태와 재사용할 코드 |
| --- | --- | --- |
| `FC-YD-100-004` | 연무장 오늘 순공·목표·달성 비율 | 하루 목표 이력 API가 있다. 연무장은 브라우저 수련록과 진행 중 수련을 더하고 있다. [UserController](../../../backend/src/main/java/com/wuxiamate/user/controller/UserController.java), [journal.js](../../../frontend/src/stores/journal.js) |
| `FC-ST-100-002`, `FC-ST-100-006`, `FC-ST-100-007` | 주간·월간·선택 기간, 일별 목표와 달성, 월간 잔디, 과목·시간대별 상세 | 화면은 로컬 기록의 시작 날짜와 총시간으로 계산한다. `focus_segments`는 Flyway V1에 이미 있다. 현재 확인한 백엔드의 수련 컨트롤러에는 입관만 있고, 세그먼트 적재는 진행 중인 출관 기능의 연결 지점이다. [StatsPanel](../../../frontend/src/components/panels/StatsPanel.vue), [FocusSessionController](../../../backend/src/main/java/com/wuxiamate/focus/controller/FocusSessionController.java), [Flyway V1](../../../backend/src/main/resources/db/migration/V1__init.sql) |
| `FC-ST-100-004`, `FC-ST-120-008` | 화산파 개인 누적·이번 주, 상위 3인 및 4~10번째 표시 행, 내 앞뒤 2명, 내 카드 | 랭킹 화면은 예시 데이터와 브라우저 시각을 사용한다. 성장 잔액과 수련 보상 원장은 이미 있으며 랭킹 테이블은 SQL 초안에 있다. [RankingPanel](../../../frontend/src/components/panels/RankingPanel.vue), [ranking.js](../../../frontend/src/lib/ranking.js), [SessionRewardService](../../../backend/src/main/java/com/wuxiamate/growth/service/SessionRewardService.java) |
| `FC-ST-900-005`, `FC-ST-900-009` | 수련 이벤트 출처·내용으로 의심 건 확인, 매시 양쪽 랭킹 저장, 7일 보관 | `session_events`에는 `source`, `payload`가 있다. 랭킹 배치와 보존 배치는 추가한다. 하루 내공 상한과 관리자 화면은 명세 범위에 없다. [이벤트 데이터 설계](../../backend/02-focus-session.md#3-이벤트), [랭킹 ERD](../../backend/00-erd.md#ranking_snapshots--화산파-랭킹-매시-스냅숏-v07-신규) |

`FC-ST-100-003` 문파 대 문파는 삭제된 항목이다. 오늘 얻은 내공은 성장의 `FC-YD-100-006` 계약을 사용한다.

## 기능 ID별 구현 순서

수련 구현이 곧 연결되는 일정이라면 `FC-YD-100-004`에서 출관 데이터가 집계에 들어오는 경로를 먼저 확인한다. 테스트 DB에 확정 세션과 구간을 넣어 API 구현을 시작하고, 출관 코드가 합쳐지는 시점에 같은 검증을 실제 출관으로 한 번 더 실행한다.

| 순서 | 기능 ID | 작업과 완료 조건 |
| --- | --- | --- |
| 1 | `FC-YD-100-004` 오늘 수련 현황 | 오늘 API에 `AppTime`, `ENDED`·`FOCUS` 구간 조회, 적용 목표 조회를 연결한다. 출관 전후를 비교해 종료된 순공만 오늘 합계에 들어오고, 목표 초와 달성률이 맞는지 확인한다. 이후 통계에서 같은 집계 코드를 사용한다. |
| 2 | `FC-ST-100-002` 순공 통계 | 오늘 집계를 포함 양끝 날짜의 기간으로 확장한다. 주간·월간·직접 선택, 일별 순공·목표·달성을 제공한다. 자정 분할, 목표 변경일, 기록 없는 날을 검증한다. |
| 2에 포함 | `FC-ST-100-006` 잔디 달력 | 002의 `days[]`를 달력에 사용한다. 순공 0일과 목표가 없는 날을 구분하며, 날짜를 선택하면 그날 상세를 조회한다. 상세 갱신까지 확인하면 이 행도 완료한다. |
| 3 | `FC-ST-100-007` 과목별·시간대별 순공 | 같은 통계 API의 `breakdown`을 채운다. 전체 기간 또는 선택일을 집계하고, 삭제된 과목은 ‘과목 없음’으로 표시한다. 일별 합, 과목 합, 시간대 합이 해당 범위의 총 순공과 일치해야 한다. |
| 4 | `FC-ST-900-009` 랭킹 매시 집계 | Flyway 스냅숏 스키마와 집계 서비스부터 만든다. 누적·이번 주, 직전 대비 변동, `NEW`, 7일 보관을 검증한다. 동일 시각 재실행이나 한 탭 실패가 중복·부분 집계를 만들지 않아야 한다. |
| 5 | `FC-ST-100-004` 화산파 내공 랭킹 | 009의 스냅숏으로 상위 10명과 내 앞뒤 2명을 제공한다. 공동 순위, 내 줄 중복 제거, 탈퇴 신청·개발 계정 숨김, 이번 주 순공을 확인한다. 퀘스트 보상 지급이 연결되면 다음 성공 배치의 양 탭 점수까지 검증한다. |
| 5에 포함 | `FC-ST-120-008` 내 순위 카드 | 004와 같은 응답에 `me`, 회원 수, 상위 비율, 집계 시각을 제공한다. 미진입과 집계 전 상태에서 카드가 올바르게 표시되는지 확인한다. |
| 6 | `FC-ST-900-005` 부정 의심 확인 | 수련 보상 원장 → 보상 판정 → 수련 이벤트의 `source`·`payload`를 따라 지급 근거를 확인한다. 이벤트 저장과 추적 가능 여부는 출관 연동 때 함께 점검하고 배포 전 실제 지급 사례로 검증한다. |

잔디 달력의 일별 데이터는 `FC-ST-100-002`와 함께 제공하고, 날짜별 상세 전환은 `FC-ST-100-007`에 연결한 뒤 완료한다. 랭킹 조회 API를 먼저 연결해야 할 경우 테스트에서 같은 스키마에 스냅숏을 넣어 목록과 내 카드를 개발하고, 이후 매시 집계가 만든 스냅숏으로 검증한다.

## 구현 기록

- MySQL 8.4에서 백엔드 `clean verify` 104개, 프론트 단위 테스트 96개, 관련 Playwright 30개와 프로덕션 빌드를 확인했다. 프로덕션 Vue가 테스트 MySQL에 연결된 Spring 서버의 오늘 순공, 기간 통계, 두 랭킹 탭을 표시하는 것도 브라우저에서 확인했다.
- 백엔드 순공 조회는 `statistics`, 집계·스냅숏 조회·정기 작업은 `ranking` 패키지에 있다. 랭킹 스키마를 V5로 적용하고 퀘스트 지급 코드는 수령 시각을 원장에 넣을 수 있도록 V6에 지급 출처·외래 키를 추가했다. 스냅숏은 배치 또는 사용자 완전 삭제 시 외래 키가 같이 정리한다.
- 부정 의심 지급은 읽기 권한으로 [내공 원장 확인 SQL](../../backend/sql/ranking_reward_evidence.sql)을 실행해 확인한다. 첫 바인드 변수는 확인할 `inner_power_ledger.id` UUID다. 출관 보상은 관련 수련 이벤트를 발생 시각·순번으로, 퀘스트 보상은 수령 시각과 진행도 근거를 반환한다.
- 현재 브랜치에서는 테스트가 종료 세션과 구간을 MySQL에 넣거나 기존 보상 정산 서비스를 호출한다. 수동·자동 출관 기능과 퀘스트 받기 화면이 합쳐질 때 같은 응답을 해당 화면에서 확인한다.
- 기간이 366일을 넘으면 `calendarMonth=YYYY-MM-01`로 표시할 달을 지정한다. `days[]`만 해당 월로 제한하고, 전체 합계와 기간 상세 조회는 선택한 기간을 사용한다. 월요일 0시에 지난주 랭킹은 숨긴다. 누적 탭은 직전 누적 순위를 유지하면서 새 주 집계 전까지 주간 순공을 빈 값으로 표시한다.

## API 계약 초안

| 요청 | 응답 | 동작 |
| --- | --- | --- |
| `GET /api/stats/focus/today` | `date`, `focusSeconds`, `goalSeconds`, `achievementPercent`, `goalAchieved` | 서버의 KST 오늘 기준. 종료된 수련이 없으면 순공 0. 오늘 목표 이력이 없는 기존 계정은 현행 기본값 120분 적용 |
| `GET /api/stats/focus?from=YYYY-MM-DD&to=YYYY-MM-DD` | `from`, `to`, `calendarMonth`, `totalFocusSeconds`, `days[]`, `breakdown` | `from`과 `to`는 포함. `detailDate`로 상세 날짜를, `calendarMonth`로 일별 차트가 표시할 월을 지정한다. 366일 초과 기간은 `calendarMonth`가 필요하다. 잘못된 날짜나 범위는 `400 VALIDATION_FAILED` |
| `GET /api/rankings/hwasan?period=TOTAL\|WEEK` | `period`, `periodStart`, `capturedAt`, `memberCount`, `top[]`, `nearMe[]`, `me` | 최신 성공 스냅숏을 반환하며 행이 없는 성공 집계에도 메타데이터를 유지한다. 조회할 기간에 성공 집계가 한 번도 없으면 `capturedAt: null`, `memberCount: null`, 빈 목록을 반환한다. `periodStart`는 WEEK에서 KST 월요일 날짜, TOTAL에서 `null` |

- `days[]`는 `date`, `focusSeconds`, `goalSeconds`, `achievementPercent`, `goalAchieved`를 제공한다. 기록이 없는 날도 순공 0을 반환한다. `breakdown`은 `detailDate`를 지정하면 그날, 생략하면 전체 기간의 `focusSeconds`, `subjects[]`, `timeBuckets[]`를 제공한다. 날짜 선택으로 상단 합계와 일별 데이터의 기간은 바뀌지 않는다.
- 랭킹 행은 `position`, `rank`, `changeType`(`NEW`, `UP`, `DOWN`, `SAME`), `rankDelta`, `nickname`, `realmCode`, `stageLabel`, `score`, `weekFocusSeconds`, `isMe`를 제공한다. `rankDelta`는 직전 순위 − 현재 순위이며 `NEW`에서 `null`이다. `me`는 랭킹 행과 `topPercent`를 제공하고 미진입이면 `null`이다. 단상과 생략 표시, 초 단위 포맷은 화면에서 처리한다.
- 두 API는 세션의 `@LoginUser`를 사용한다. DB와 API의 시간 집계 단위는 초이며, 경계는 `AppTime`에서 계산한다. 응답 시각은 ISO 8601 UTC로 제공한다.

## 1. 순공 통계 API 선개발

대상 파일은 신규 `backend/src/main/java/com/wuxiamate/statistics/{controller/FocusStatisticsController.java,service/FocusStatisticsService.java,dao/FocusStatisticsDao.java}` 및 `backend/src/main/resources/mapper/FocusStatisticsDao.xml`이다. 응답 DTO는 해당 도메인 `dto/response`에 둔다.

- [ ] `FocusStatisticsApiTest`에 종료 세션과 FOCUS 구간을 SQL로 넣고 `today(UUID userId)`와 `range(UUID userId, LocalDate from, LocalDate to, LocalDate detailDate)`를 로그인 세션으로 호출한다. `23:30~00:30`은 양쪽 날짜 1,800초씩, 하루·과목·시간대 합계는 3,600초를 기대한다. `ACTIVE`, `DISCARDED`, `AWAY`, `UNKNOWN`, `PAUSED` 및 다른 사용자 기록은 제외한다.
- [ ] DAO는 `WHERE s.user_id = ? AND s.status = 'ENDED' AND g.state = 'FOCUS'`와 겹침 조건 `g.started_at < toExclusive AND g.ended_at > fromInclusive`를 사용한다. 세션 시작일에 범위를 걸지 않는다. 과목은 `subject_id`로 왼쪽 조인하고 없는 값은 ‘과목 없음’ 한 그룹에 넣는다. 삭제 전후 총 순공과 내공은 보존된다. 과목 표시 색은 기존 `colorKey`를 사용한다.
- [ ] `AppTime.dayRange`로 한국 날짜의 시작과 종료 다음 날 0시를 UTC로 바꾼다. 잘라낸 구간을 한국 자정과 기존 화면 시간대 경계인 `00–06`, `06–12`, `12–18`, `18–24`에서 나누고 같은 결과에서 일별·과목별·시간대별 합계를 구한다. 목표는 날짜별 `effective_from <= date`인 최신값을 적용한다. 오늘 적용 이력이 없으면 두 통계 API 모두 `UserDailyGoal.DEFAULT_MINUTES`를 쓰고, 첫 목표 전 과거일과 미래일의 목표·달성은 `null`로 표현한다. 달성 여부는 초로 비교하고 백분율은 반올림한 실제 비율을 제공한다.
- [ ] `06:00`을 가로지르는 20분이 인접 두 시간대에 600초씩 들어가는지 확인한다. 120분 목표를 180분으로 바꾼 날 전후, 목표 미설정·기록 없는 날, 월말과 윤일, 역전 범위 및 타 계정 격리를 검사한다. 선택일의 상세 합은 해당 일별 행과 같아야 한다. `today`와 오늘 하루 범위의 값도 같다.
- [ ] `backend`에서 `.\mvnw.cmd '-Dtest=FocusStatisticsApiTest,AppTimeTest' test`를 실행한다. MySQL 8.4에서 조회 결과와 실행 계획을 확인하고, 병목이 확인되면 세션의 사용자·상태·종료시각이나 구간 인덱스를 검토한다.

## 2. 랭킹 스냅숏과 조회 API 선개발

대상 파일은 신규 `backend/src/main/java/com/wuxiamate/ranking/{controller/RankingController.java,service/RankingQueryService.java,service/RankingSnapshotService.java,dao/RankingDao.java,scheduler/RankingScheduler.java}`, `backend/src/main/resources/mapper/RankingDao.xml`, 다음 가용 Flyway 버전의 `__hwasan_ranking.sql`이다. DTO는 `ranking/dto/response`에 둔다. 현재 운영용 마이그레이션은 V1~V4이며, V5 초안의 랭킹 부분을 출발점으로 쓴다.

- [ ] `RankingApiTest`에서 Flyway 적용 후 `user_growth`, `inner_power_ledger`, `focus_segments`에 표본을 넣는다. 동일한 두 점수의 순위는 `1, 1, 3`, 표시 위치는 `1, 2, 3`을 기대한다. 주간 0점, 개발용 `ADMIN`, 탈퇴 신청 회원, 원장이 비어 있는 전원을 포함해 검증한다.
- [ ] `ranking_snapshot_runs`에 UTC 정각 `hour_slot` 고유 키, 실제 `captured_at`, KST `week_start`, 집계 당시 `member_count`를 둔다. `ranking_snapshots`는 배치·기간·사용자 고유 키, 표시 위치 인덱스, 사용자 인덱스를 둔다. `capture()`가 서버 시각에서 시간 슬롯을 구하고, 양쪽 집계는 같은 DB 읽기 스냅숏을 사용한다. 배치 행과 `TOTAL`·`WEEK` 행을 한 트랜잭션에서 공개한다. 중복 실행은 배치 키 충돌로 식별해 이미 처리된 시각으로 보고 종료한다. 다른 DB 예외는 실패로 처리하며 다음 정각까지 같은 기간의 직전 정상 집계를 보여 준다. 실행한 시점의 데이터를 과거 슬롯의 결과로 발행하지 않는다.
- [ ] `TOTAL`은 `user_growth.inner_power`를 쓴다. `WEEK`는 원장의 모든 항목을 KST 월요일 0시부터 실제 집계 시각 직전까지 합산하고 순점수가 양수인 경우에 순위를 매긴다. `SESSION_REWARD`는 현재 지급 코드처럼 종료 시각을 원장에 기록한다. `REWARD_ADJUST`는 반영 시각, `QUEST_REWARD`는 수령 시각을 쓴다. 두 랭킹의 `weekFocusSeconds`는 종료 수련 구간과 주간 범위의 겹친 시간 합계를 사용자별로 계산한다. 랭킹의 주간 점수와 순공은 서로 다른 집계다.
- [ ] 배치 대상은 `HWASAN / ACTIVE / USER`다. `RANK() OVER (ORDER BY score DESC)`는 점수만 사용한다. 표시 위치는 `ROW_NUMBER() OVER (ORDER BY score DESC, user_id ASC)`로 고정한다. 상위 10개 표시 위치와 내 위치 앞뒤 2개씩을 조회하고 중복 제거한다. 단상 3자리는 표시 위치를 사용하고 공동 순위 숫자는 그대로 보인다. `memberCount`와 `topPercent = ceil(rank * 100 / memberCount)`의 분모는 집계 당시 활성 화산파 일반 회원 수다.
- [ ] 스냅숏에 집계 시점의 누적 내공과 `realm_code`를 보관한다. 두 탭 모두 이 누적 내공으로 경지 내 `0.3 / 0.6 / 0.9` 단계를 계산한다. 재판정 이후에도 성장 기능이 저장한 경지를 유지한다. 무호는 조회 시 조인하고 현재 탈퇴 신청·개발 계정은 응답에서 바로 숨긴다. 다음 정각에 정상 회원으로 전체 순위를 다시 산정한다.
- [ ] `RankingQueryService.get(UUID userId, RankingPeriod period)`는 한 읽기 트랜잭션에서 같은 배치의 메타데이터와 행을 조회한다. WEEK 현재·직전 조회는 현재 `week_start`로 제한한다. 직전에는 가장 최근에 성공한 같은 기간 배치를 사용한다. 첫 진입과 새 주 첫 진입을 `NEW`로 반환한다. 아직 현재 주 배치가 없으면 지난주 랭킹을 대신 보여 주지 않는다.
- [ ] KST 매시 정각 실행과 새벽 7일 초과 배치 정리를 추가한다. 정리 범위는 `captured_at < now - 7일`이고 배치 삭제 시 행도 함께 정리한다. `AccountPurgeServiceImpl`의 사용자 완전 삭제 시 DB 외래 키가 랭킹 행을 정리한다. 집계 성공·실패·소요 시간과 양 탭 행 수를 남긴다. 부정 의심 건은 해당 지급의 `session_rewards.session_id`를 통해 `session_events.source`와 `payload`를 운영 점검에서 확인할 수 있게 한다.
- [ ] `RankingApiTest`와 `RankingRewardEvidenceTest`로 월요일 0시 전후 원장, 동점, 내 줄의 상위권 중복, 빈 랭킹, 연속 집계·중간 실패·재실행, 7일 삭제, 계정 완전 삭제, 이벤트 추적을 검증한다. `backend`에서 `.\mvnw.cmd '-Dtest=RankingApiTest,RankingRewardEvidenceTest,AccountRecoveryTest' test`를 실행한다.

## 3. 진행 중인 수련·퀘스트 기능과 연결

- [ ] **수련 개발과 지금 맞출 계약.** 입관에서 소유권을 확인한 과목 ID가 `focus_sessions.subject_id`로 들어가고, 출관에서 `ENDED` 상태와 확정 `FOCUS` 구간·`focus_seconds`·내공 정산이 일관되게 보여야 한다. 세그먼트 경계는 정수 초, `(session_id, seq)`는 고유, `ENDED` 양수 순공 세션의 FOCUS 합은 세션 순공과 같아야 한다. 이 계획에는 수련 상태 머신 구현 작업을 포함하지 않는다.
- [ ] **통계·랭킹 API는 먼저 완료.** 테스트 DB의 실제 스키마에 준비한 고정 시각 자료로 조회·집계·빈 상태를 입증한다. 운영 응답도 같은 경로를 쓰므로 수련 기능 연결 전에는 DB에 있는 만큼의 결과를 반환한다. 프론트에는 위 계약으로 연결할 수 있도록 응답 예시를 전달한다.
- [ ] **출관 연결 검증.** 수동 출관과 자동 출관 각각에서 응답 직후 오늘·기간 API가 갱신되고, 다음 성공 배치에서 두 랭킹의 주간 순공·점수에 반영되는지 확인한다. 동일 출관 재시도 후 세션·FOCUS 초·원장 항목이 한 번만 추가되어야 한다. 배포 전 `ENDED` 및 `focus_seconds > 0`이면서 구간 합이 불일치하는 기록을 점검한다. 실제 누락이 있으면 남아 있는 이벤트로 구간을 복구할 수 있는지 확인한 뒤 공개한다.
- [ ] **퀘스트 연결 검증.** 실제 퀘스트 지급 경로는 구현 중인 수련 코드와 별개의 후속 작업이다. 랭킹은 현재 원장 타입을 열거하지 않고 합산하므로 API와 스냅숏부터 구현할 수 있다. `quest_claims` 및 `QUEST_REWARD`가 Flyway에 적용되면 수령 1회로 원장과 `user_growth`가 함께 갱신되고 다음 배치에서 양쪽 점수에 포함되는지 검증한다. 이 검증이 끝나면 명세의 퀘스트 포함 조건을 완료로 본다.
- [ ] **화면 연결 검증.** `StatsPanel`과 연무장의 오늘 순공·목표 영역을 서버 값에 연결한다. 로컬 타이머는 수련 중 표시 경로에서 사용한다. `RankingPanel`은 실제 집계 시각, `NEW`, 스냅숏 없음, 점수 없음, 3명 미만, 공동 순위, 내 줄의 생략 표시를 확인한다. MySQL 8.4를 띄운 테스트 환경에서 `backend`의 `.\mvnw.cmd clean verify`까지 실행한다.

## 구현 전에 공유할 화면 정책

- 공동순위 표시와 10명 고정 표시를 같이 충족하려면 순위(`rank`)와 위치(`position`)를 구분한다. 공동 10위라도 표시 위치가 11인 회원은 상위 목록에서 빠질 수 있다. 내 주변 목록에서는 표시 위치가 이어지지 않을 때만 `⋮`를 그린다.
- 상위 백분율은 전체 활성 화산파 일반 회원을 기준으로 하고, 주간 순위 진입은 주간 순점수 양수를 기준으로 한다. 기존 누적 내공이 있는 주간 미진입 회원에는 ‘이번 주에 내공을 얻으면 순위에 올라요’, 누적 내공이 없는 회원에는 명세의 ‘첫 수련을 마치면 순위에 올라요’를 사용한다.
- 잔디 단계와 문구는 현행 화면에 맞춘다. API는 초와 달성률 원값을 제공하고, 목표 막대의 너비는 화면에서 100%까지 표시한다.
