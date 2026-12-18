# 00. ERD — 서버가 관리하는 데이터 (v0.7)

> 관련: 기획서 v0.2 5장 "계정과 저장 범위" · [01 인증 명세](01-auth.md) · [02 폐관 수련 명세](02-focus-session.md) · 프론트 `stores/journal.js`, `training.js`, `rooms.js`
> **와이어프레임·시안과 다르면 이 문서가 우선이에요.** 시안은 언제든 바뀔 수 있고, 이 문서는 팀 대화에서 정한 내용을 따라요 (14장 결정 기록).
> 처음 읽을 때는 **한눈에 보기 → 2. 전체 그림 → 14. 결정 기록 → 15. 프론트에 반영할 것**만 보면 돼요. 팀이 정할 질문은 모두 정했어요 (v0.6). v0.7은 추가 기능 제안(국가자격 시험일정 · 24절기 · 퀘스트 · 화산파 랭킹 · 문파 그룹 스터디 · 학습 에이전트)을 반영했어요 (16장 V5 초안).

## 한눈에 보기

- 테이블 **27개**, 도메인 **6개**(계정 · 분류 · 계획 · 수련 세션 · 성장 · 문파)예요. v0.7에서 8개를 더하고 `room_invites`를 뺐어요 (11장).
- 지금 프론트가 `localStorage`에 들고 있는 계획·수련록·시험·과목·설정, 메모리에만 있는 문파 방, 시안 값으로 박혀 있는 경지·내공을 **전부 서버로 옮기는 기준**이에요.
- 한국 사용자만 대상이라 **시간대는 `Asia/Seoul` 하나로 고정**했어요. 시간대·나라 컬럼이 없어요.
- 주소와 API에 나가는 id는 **모두 UUID**예요. 순번이 드러나지 않아서 가입자 수나 기록 수를 짐작할 수 없어요.
- 버그와 장애에 버티게 하는 장치는 아래 네 가지가 핵심이에요.
  1. **원본은 지우지 않는다** — 세션 이벤트와 내공 원장은 추가만 해요. 계산이 틀려도 원본에서 다시 계산할 수 있어요.
  2. **재시도해도 한 번만** — 입관·이벤트·출관·보상 모두 멱등 키와 UNIQUE로 막아요.
  3. **동시 요청에도 규칙은 같아요** — 진행 중 세션, 방 참가, 무호 중복에는 DB의 UNIQUE를 써요. 계획 구현에서는 사용자 행을 잠근 트랜잭션에서 겹침을 검사해요.
  4. **어떤 규칙으로 계산했는지** — 계산 버전·보상 규칙 버전·프론트 앱 버전을 남겨요. 문제가 생긴 범위를 쿼리로 찾을 수 있어요.

---

## 0. 서버에 두는 것, 두지 않는 것

| 데이터 | 저장 위치 | 이유 |
|---|---|---|
| 계정 · 소셜 로그인 수단 · 약관 동의 이력 | **DB** | 01 명세 + 어느 약관 버전에 동의했는지 |
| 로그인 세션 | **DB** (Spring Session JDBC, ERD 밖 테이블 2개) | 새 탭·브라우저 재시작·서버 재시작에도 로그인이 유지돼요 (v0.5 확정, 8장) |
| 과목 · 시험(비무) · 계획(반복 계획 포함) | **DB** | 지금은 `localStorage`라 기기를 바꾸면 사라져요 |
| 수련 세션 · 이벤트 · 구간 · 결과 | **DB** | 순공 확정은 서버가 해요 (02 명세) |
| 마지막 수련 환경 (장소 · 배경음 · 볼륨 · 과목 · 일주향 표시 · 집중 시간) | **DB** | PC와 휴대폰을 오가도 같은 준비 화면이 나와요 |
| 하루 목표 (날짜별 이력) | **DB** | 지난날은 그때의 목표로 달성 여부를 판단해요 |
| 자리 이탈 기준 · 자동 재개 · 진하게 보기 | **브라우저 또는 고정값** | 서버 계산에 쓰지 않는 화면 동작 값이에요. 서버는 프론트가 보낸 `AWAY`·`FOCUS` 이벤트만 받으면 돼요 |
| 내공 · 경지 · 보상 내역 | **DB** | 중복 지급 방지는 서버만 할 수 있어요 (M12) |
| 소속 문파 (지금은 화산파만) | **DB** (`users.sect_code`) | 화산파 랭킹을 묶는 기준이에요 |
| 화산파 랭킹 (누적 · 이번 주) | **DB** (`ranking_snapshots`, 매시 정각 스냅숏) | 지난 집계 대비 순위 변동(▲▼)을 보여 주려면 직전 순위가 있어야 해요 (v0.7) |
| 합동 수련방 · 방 멤버 · 공지 · 답변 · 참여 기록 · 방 활동 로그 | **DB** | 계속 유지되는 방이라 멤버·방 닉네임이 남아야 해요 (v0.7), 영상 공유 동의 증빙 |
| 방 비밀번호 | **DB** (`study_rooms.password_hash`, BCrypt) | 원문은 저장하지 않아요 (v0.7) |
| 국가자격 시험일정 | **DB** (`qualification_schedules`, 24시간 캐시) | 공공데이터 호출 한도와 장애에 버티게 해요 (v0.7) |
| 24절기 날짜 | **DB** (`solar_terms`) | 공공데이터(한국천문연구원)에서 연 1회 받아 둬요 (v0.7) |
| 퀘스트 목록 (일일 7 · 주간 40) · 오늘의 뽑기 | **코드** (목록 버전) · **계산** | 사용자·기간을 씨앗으로 정해진 순서라 저장하지 않아요. 받은 보상만 `quest_claims`에 남겨요 (v0.7) |
| 학습 에이전트 답변과 커리큘럼 | **DB** (`study_curricula`) | 다시 열기, 수련 일정에 담은 계획의 근거예요 (v0.7) |
| 영물 길잡이 질문 · 답변 | **저장 안 함** | 개인정보 최소 수집. 사용 횟수 제한만 서버 메모리에 둬요 (v0.7) |
| 무인 성장 단계 · 동작 · 영웅담 장 | **코드 계산** (테이블 없음) | 누적 내공으로 정해져요. 그림은 프론트 정적 자원이에요 (v0.7) |
| 방 실시간 접속·상태, 영상 공유 켜짐, WebRTC 연결 정보 | **서버 메모리 또는 Redis** (WebSocket) | 초 단위로 바뀌는 값이라 DB에 쓰지 않아요 |
| 진행 중 타이머의 매 tick | **브라우저** | 서버에는 30초마다 이벤트 묶음, 중요한 순간에는 바로 보내요 (4-4) |
| 카메라 deviceId | **브라우저** | 기기마다 다른 값이에요 |
| 타임랩스 촬영 켜기/끄기 (기본 꺼짐) | **브라우저** | 영상이 기기에만 있어서 기기마다 따로 정해요 (v0.6) |
| 기기 표시 (`deviceId`, UUID) | **브라우저** (`localStorage`) | 수련을 시작한 기기를 알아보는 값이에요. 서버는 세션에 복사해 둬요 (v0.6) |
| 카메라 프레임 · 얼굴 이미지 | **저장 안 함** | 기획서 M05 |
| 타임랩스 영상 파일 | **사용자 기기** (브라우저 IndexedDB, 최근 10개 · 합계 500MB까지) | 서버에 올리지도, 있는지 기록하지도 않아요. 출관 후 "기기에 저장" 버튼으로 PC나 휴대폰에 내려받아요 (v0.3 확정) |
| 배경음 재생 상태 | **브라우저** | 기획서 M10 |
| 경지 기준표 | **코드 계산** (테이블 없음) | 5장 참고 |
| "최근 사용" 로그인 제공자 | **브라우저** | 01 명세 2장 |

**v0.3에서 뺀 것:** 비급·무공 성취·칭호·장소 해금(프론트에 없는 기능), 운영자용 관리 기능(관리자 보정·계정 정지·감사 로그), 시간대 설정, 공개 방 목록·내보내기·방 채팅.

**v0.7에서 바뀐 것:** 공개 방 목록을 다시 넣었어요(카테고리별, 비밀번호 방). 초대 코드(`room_invites`)와 문파 대 문파 랭킹은 뺐어요. 내보내기·방 채팅은 여전히 없어요.

---

## 1. 설계 원칙

| # | 원칙 | 적용한 곳 |
|---|---|---|
| 1 | **원본과 계산 결과를 나눠요.** 원본은 수정·삭제하지 않고, 계산 결과는 언제든 원본에서 다시 만들 수 있게 해요 | `session_events`(원본) → `focus_segments`, `focus_sessions`의 결과 컬럼(계산). `calc_version`으로 어떤 계산기로 만든 값인지 남겨요 |
| 2 | **내공은 돈처럼 다뤄요.** 잔액만 고치지 않고 원장에 항목을 추가해요. 틀린 지급은 반대 금액 항목으로 바로잡아요 | `inner_power_ledger`(추가만) + `user_growth.inner_power`(잔액 캐시) |
| 3 | **재시도해도 한 번만 처리돼요** | `focus_sessions (user_id, client_key)`, `session_events (session_id, event_id)`, `session_rewards.session_id` UNIQUE |
| 4 | **동시 요청에도 규칙을 지켜요.** | UNIQUE와 생성 컬럼으로 진행 중 세션 1개, 들어가 있는 방 1개, 방마다 같은 방 닉네임 1개, 기간마다 퀘스트 보상 1번, 같은 이름 과목 1개, 같은 무호 1개를 보장해요. 계획 겹침은 사용자 행 잠금과 함께 검사해요 (4-3). |
| 5 | **지우지 말고 숨겨요.** 시험·계획을 지워도 지난 기록은 그대로 보여요 (M03 "과거 기록의 표시를 유지"). 예외로 **과목은 지우면 모든 곳에서 사라져요** (v0.3 확정) | `deleted_at`(soft delete). 과목은 하드 삭제 + FK `SET NULL` |
| 6 | **시계 두 개를 모두 남겨요.** 프론트 시계(계산 기준)와 서버 시계(받은 시각)가 다르면 원인을 찾을 수 있어요 | `session_events.occurred_at` + `created_at`, `focus_sessions.last_seen_at` |
| 7 | **동시 수정은 버전으로 막아요.** 두 탭에서 같은 계획을 고쳐도 나중 저장이 앞의 것을 몰래 덮지 않아요 | MyBatis UPDATE의 `WHERE version = #{version}` 조건, 성공 시 `version = version + 1` |
| 8 | **외부에 순번을 드러내지 않아요.** 주소에 `#2483`이 보이면 서비스 규모가 드러나고, 숫자만 바꿔 남의 기록을 찔러 볼 수 있어요 | 모든 PK는 UUID(v7). 화면 번호는 사용자별 회차(`round_no`) |
| 9 | **InnoDB 스키마는 마이그레이션 파일로 관리해요.** UNIQUE·CHECK·외래 키·생성 컬럼을 같은 SQL에 정의해요 | Flyway `V1__init.sql` (8장) |

---

## 2. 전체 그림 (관계만)

**도메인 지도** — 화살표는 FK의 부모 → 자식이에요. `users`는 거의 모든 테이블의 주인이라 소유 선은 생략했어요. 빨간 테두리는 추가만 하는 원본·이력, 점선은 계산 결과·캐시예요.

```mermaid
flowchart LR
  subgraph ACC["계정"]
    users
    social_accounts
    user_terms_agreements
    user_settings
    user_daily_goals
  end
  subgraph TAX["분류"]
    subjects
    exams
    exam_subjects
    qualification_schedules
  end
  subgraph PLN["계획"]
    plan_series
    plans
    study_curricula
  end
  subgraph FOC["수련 세션"]
    focus_sessions
    session_events
    focus_segments
  end
  subgraph GRW["성장"]
    user_growth
    session_rewards
    inner_power_ledger
    quest_claims
    ranking_snapshots
    solar_terms
  end
  subgraph ROM["문파"]
    study_rooms
    room_members
    room_participations
    room_notices
    room_notice_replies
    room_activity_logs
  end
  users --> social_accounts
  users --> user_terms_agreements
  users --> user_settings
  users --> user_daily_goals
  users --> user_growth
  exams --> exam_subjects
  subjects --> exam_subjects
  plan_series --> plans
  study_curricula --> plans
  qualification_schedules --> exams
  subjects --> plans
  exams --> plans
  subjects --> focus_sessions
  exams --> focus_sessions
  plans --> focus_sessions
  focus_sessions --> session_events
  focus_sessions --> focus_segments
  focus_sessions --> session_rewards
  session_rewards --> inner_power_ledger
  quest_claims --> inner_power_ledger
  solar_terms -.-> session_rewards
  study_rooms --> room_members
  room_members --> room_participations
  study_rooms --> room_notices
  room_notices --> room_notice_replies
  room_members --> room_notice_replies
  study_rooms --> room_activity_logs
  classDef origin stroke:#A8322A,stroke-width:2px
  classDef derived stroke:#3E7A6C,stroke-width:2px,stroke-dasharray:5 4
  classDef cache stroke:#B08A3E,stroke-width:2px,stroke-dasharray:2 3
  class session_events,inner_power_ledger,room_activity_logs,user_terms_agreements origin
  class focus_segments derived
  class user_growth,ranking_snapshots,qualification_schedules,solar_terms cache
```

**관계와 개수(카디널리티)**

```mermaid
erDiagram
    users ||--|| social_accounts : "로그인 수단"
    users ||--o{ user_terms_agreements : "약관 동의"
    users ||--|| user_settings : "설정"
    users ||--o{ user_daily_goals : "하루 목표 이력"
    users ||--|| user_growth : "경지·내공 잔액"
    users ||--o{ subjects : "소유"
    users ||--o{ exams : "소유"
    users ||--o{ plan_series : "소유"
    users ||--o{ plans : "소유"
    users ||--o{ focus_sessions : "수련"
    exams ||--o{ exam_subjects : "시험의 과목"
    subjects ||--o{ exam_subjects : "과목의 시험"
    qualification_schedules |o--o{ exams : "공공데이터 회차"
    users ||--o{ study_curricula : "학습 에이전트"
    study_curricula |o--o{ plans : "수련 일정에 담기"
    plan_series |o--o{ plans : "반복으로 만든 날짜별 계획"
    subjects |o--o{ plans : "과목"
    exams |o--o{ plans : "비무"
    subjects |o--o{ focus_sessions : "과목"
    exams |o--o{ focus_sessions : "비무"
    plans |o--o{ focus_sessions : "계획에서 시작"
    focus_sessions |o--o{ plans : "밀어낸 계획"
    focus_sessions ||--o{ session_events : "원본 이벤트"
    focus_sessions ||--o{ focus_segments : "계산된 구간"
    focus_sessions ||--o| session_rewards : "출관 보상 판정"
    session_rewards ||--o{ inner_power_ledger : "지급·조정"
    users ||--o{ inner_power_ledger : "내공 원장"
    users ||--o{ quest_claims : "퀘스트 보상"
    quest_claims ||--o| inner_power_ledger : "퀘스트 지급"
    users ||--o{ ranking_snapshots : "매시 순위"
    users ||--o{ study_rooms : "방장"
    study_rooms ||--o{ room_members : "멤버"
    users ||--o{ room_members : "방 닉네임"
    study_rooms ||--o{ room_participations : "입장 기록"
    room_members ||--o{ room_participations : "입장 기록"
    study_rooms ||--o{ room_notices : "공지"
    room_notices ||--o{ room_notice_replies : "답변"
    room_members ||--o{ room_notice_replies : "답변 작성"
    study_rooms ||--o{ room_activity_logs : "방 활동"
```

| 도메인 | 테이블 | 백엔드 패키지 |
|---|---|---|
| 계정 | `users`, `social_accounts`, `user_terms_agreements`, `user_settings`, `user_daily_goals` | `user`, `auth` |
| 분류 | `subjects`, `exams`, `exam_subjects`, `qualification_schedules` | `subject` (+ `exam`, `qualification`) |
| 계획 | `plan_series`, `plans`, `study_curricula` | `plan` (+ `agent`) |
| 수련 세션 | `focus_sessions`, `session_events`, `focus_segments` | `focus` |
| 성장 | `user_growth`, `session_rewards`, `inner_power_ledger`, `quest_claims`, `ranking_snapshots`, `solar_terms` | `growth` (+ `quest`, `ranking`) |
| 문파 | `study_rooms`, `room_members`, `room_participations`, `room_notices`, `room_notice_replies`, `room_activity_logs` | `room` (신규) |

---

## 3. 공통 규칙

- **PK는 Java에서 생성한 UUIDv7**이에요. UUIDv7 앞부분에는 생성 시각이 들어가고, 주소에 넣어도 순번은 드러나지 않아요. DB의 UUID 컬럼은 모두 `CHAR(36) CHARACTER SET ascii COLLATE ascii_bin`이고, API에는 하이픈이 포함된 UUID 문자열을 보내요.
  - 예외: 사용자와 1:1인 테이블(`user_settings`, `user_growth`)은 `user_id`가 PK, 연결만 담는 `exam_subjects`는 `(exam_id, subject_id)`가 PK예요.
  - 화면에 보이는 번호("제 37회 수련")는 id가 아니라 **사용자별 회차** `focus_sessions.round_no`예요.
- **시각**은 전부 UTC 값을 담는 `DATETIME(6)`(Java `Instant`를 UTC `LocalDateTime`으로 변환). **"오늘"과 날짜는 항상 한국 시간(`Asia/Seoul`)** 기준이에요. 날짜만 있는 값(시험 날짜, 하루 목표 적용일, 반복 시작·종료일)은 `DATE`(Java `LocalDate`)예요 (7장).
- **enum**은 `VARCHAR` + `CHECK`로 둬요. 값을 추가할 때 코드와 마이그레이션을 함께 갱신해요.
- **문자열**은 서버가 앞뒤 공백을 지우고 저장해요. `VARCHAR(n)`의 n은 글자 수예요. 테이블 기본 정렬 규칙은 대소문자를 구분하는 `utf8mb4_0900_bin`이에요. 무호 중복은 별도로 `LOWER(nickname)`을 비교해요.
- 수정되는 테이블은 `created_at`, `updated_at`을, 추가만 하는 테이블(이벤트, 원장, 로그, 동의 이력)은 `created_at`(또는 그에 해당하는 시각)만 가져요.
- `deleted_at`이 있는 테이블은 **활성 목록을 조회할 때** MyBatis SQL에 `deleted_at IS NULL`을 붙여요. 지난 기록에 연결된 이름을 보여 줄 때는 해당 행도 읽어요.
- 다른 사람의 데이터에 접근하면 **404**예요 (02 명세 6장). 모든 사용자 소유 테이블에 `user_id`가 있거나, 부모를 따라가면 `user_id`가 나와요.

---

## 4. 도메인별 ERD와 테이블 명세

### 4-1. 계정

```mermaid
erDiagram
    users ||--|| social_accounts : "로그인 수단"
    users ||--o{ user_terms_agreements : "약관 동의"
    users ||--|| user_settings : "설정"
    users ||--o{ user_daily_goals : "하루 목표 이력"
    users {
        char(36) id PK
        varchar nickname UK "무호 2~12자, 중복 불가"
        varchar sect_code "소속 문파 HWASAN"
        varchar role "USER, ADMIN"
        varchar status "ACTIVE, WITHDRAWN"
        datetime(6) withdrawn_at "탈퇴 신청 시각"
        datetime(6) created_at
        datetime(6) updated_at
    }
    social_accounts {
        char(36) id PK
        char(36) user_id FK
        varchar provider "GOOGLE, KAKAO, NAVER"
        varchar provider_user_id
        varchar email "참고용, NULL 가능"
        datetime(6) last_login_at
        datetime(6) created_at
    }
    user_terms_agreements {
        char(36) id PK
        char(36) user_id FK
        varchar terms_type "SERVICE, PRIVACY, AGE_14, MARKETING"
        varchar terms_version
        boolean agreed "동의 또는 철회"
        datetime(6) decided_at
    }
    user_settings {
        char(36) user_id PK, FK
        json training_setup "마지막 수련 환경"
        int version
        datetime(6) updated_at
    }
    user_daily_goals {
        char(36) id PK
        char(36) user_id FK
        smallint goal_minutes "하루 순공 목표"
        date effective_from "적용 시작일"
        datetime(6) created_at
        datetime(6) updated_at
    }
```

#### `users` — 서비스 사용자 (01 명세 + 컬럼 추가)

| 컬럼 | 타입 | 제약 | 설명 | 비고 |
|---|---|---|---|---|
| id | CHAR(36) | PK |  | 모든 사용자 소유 테이블의 `user_id`가 가리키는 기준 키예요. 순번이 아니라서 방 참여자 목록·랭킹 응답에 들어가도 가입자 수가 드러나지 않아요 |
| nickname | VARCHAR(12) | NOT NULL, `nickname_lower`에서 UNIQUE | 무호. 2~12자, **중복 불가**. 설정에서 바꿀 수 있어요 | 상태판·방 참여자 목록·랭킹에 보이는 이름이에요. 같은 방에서 사람을 구분하는 기준이라 겹치면 안 돼요 |
| nickname_lower | VARCHAR(12) | 생성 컬럼, UNIQUE | `LOWER(nickname)` | 대소문자와 관계없이 무호 중복을 막아요 |
| sect_code | VARCHAR(20) | NOT NULL, 기본 `HWASAN` | 소속 문파. 지금은 `HWASAN`(화산파)만 있어요 | 화산파 랭킹에서 이 사람을 어느 문파 순위에 넣을지 정하고, 상태판·설정의 "화산문파" 표시에 써요 |
| role | VARCHAR(10) | NOT NULL, 기본 `USER` | `USER` / `ADMIN`. `ADMIN`은 **개발용 슈퍼 계정 하나**뿐이에요 | 개발 환경의 admin 입장 버튼이 이 계정으로 로그인해요. 랭킹에서 빼는 기준이기도 해요 |
| status | VARCHAR(12) | NOT NULL, 기본 `ACTIVE` | `ACTIVE` / `WITHDRAWN`(탈퇴 신청, 30일 안에 복구 가능) | 로그인할 때 복구 안내를 띄울지, API를 막을지 정해요 |
| withdrawn_at | DATETIME(6) | NULL | 탈퇴 신청 시각 (6장) | 30일이 지났는지 판단해 정리 작업이 삭제 대상을 골라요. 복구하면 NULL로 돌아가요 |
| created_at / updated_at | DATETIME(6) | NOT NULL |  | 가입 시각("입문 n일째" 계산)과 마지막 정보 변경 시각이에요 |

- `LOWER(nickname)` 생성 컬럼 `nickname_lower`에 UNIQUE 인덱스 `uk_users_nickname_lower`를 걸어요. 영문 대소문자만 다른 무호("Hwa"와 "hwa")도 같은 이름으로 봐요 (v0.3 확정). 두 사람이 같은 이름을 동시에 골라도 DB가 하나만 받아요 → 409 `NICKNAME_TAKEN`.
- 무호는 설정에서 **횟수 제한 없이** 바꿀 수 있어요 (v0.3 확정).
- `CHECK (char_length(nickname) BETWEEN 2 AND 12)` · `CHECK ((status = 'WITHDRAWN') = (withdrawn_at IS NOT NULL))`
- 탈퇴 신청 중인 계정도 무호를 그대로 가지고 있어요. 복구하면 같은 이름으로 돌아와야 해서요. 30일 뒤 계정이 지워질 때 이름이 풀려요.
- **개발용 슈퍼 계정:** local·dev 프로필에서만 만들고(시드 데이터), 운영 DB에는 만들지 않아요. 운영자용 관리 화면과 사용자 로그 분석 페이지는 **이 서비스 밖에서 따로** 만들어요 (v0.3 확정).

#### `social_accounts` — 로그인 수단 (사용자당 1개, v0.5)

| 컬럼 | 타입 | 제약 | 설명 | 비고 |
|---|---|---|---|---|
| id | CHAR(36) | PK |  | 소셜 연결 한 건을 가리키는 키예요 |
| user_id | CHAR(36) | FK → users, NOT NULL, **UNIQUE** | 사용자당 1행 | 이 소셜 계정으로 로그인하면 어느 사용자로 들어갈지 정해요 |
| provider | VARCHAR(20) | NOT NULL | `GOOGLE` / `KAKAO` / `NAVER` | 어느 제공자인지 구분해요. `provider_user_id`와 함께 로그인할 사용자를 찾는 열쇠예요 |
| provider_user_id | VARCHAR(100) | NOT NULL |  | 로그인할 때 기존 회원인지 판별해요. 이메일이 바뀌어도 변하지 않는 값이라 이걸로 찾아요 |
| email | VARCHAR(255) | NULL | 참고용 | 문의 대응·계정 확인 참고용이에요. 로그인 판별에는 쓰지 않아요 |
| last_login_at | DATETIME(6) | NOT NULL |  | "로그인이 안 돼요" 문의 확인에 써요 |
| created_at | DATETIME(6) | NOT NULL |  | 이 소셜 계정으로 가입한 시각이에요 |

- **소셜 계정 하나 = 계정 하나 (v0.5 확정).** Google로 가입한 사람이 카카오로 로그인하면 **다른 계정**으로 새로 가입해요. 이메일이 같아도 합치지 않고, 설정의 "계정 연결" 기능도 없어요. 그래서 연결 해제 규칙도 필요 없어요.
- `UNIQUE (provider, provider_user_id)` — 같은 소셜 계정으로 계정을 두 개 만들 수 없어요.
- `UNIQUE (user_id)` — 사용자당 로그인 수단 1개.
- 테이블은 그대로 나눠 둬요. `users`는 "누구인가"만, 이 테이블은 "어떻게 들어오는가"만 맡아서 인증 코드가 다른 도메인에 흔들리지 않아요.
- 비밀번호·제공자 토큰 컬럼은 **없어요**.
- **탈퇴 신청 중에도 지우지 않아요.** 30일 안에 같은 소셜 계정으로 로그인하면 이 행으로 계정을 찾아 복구 화면을 보여 줘요.

#### `user_terms_agreements` — 약관 동의 이력 (추가만, v0.3 신규)

| 컬럼 | 타입 | 제약 | 설명 | 비고 |
|---|---|---|---|---|
| id | CHAR(36) | PK |  | 동의 한 건을 가리키는 키예요 |
| user_id | CHAR(36) | FK → users, NOT NULL |  | 누가 동의했는지 정해요 |
| terms_type | VARCHAR(20) | NOT NULL | `SERVICE`(이용약관, 필수) / `PRIVACY`(개인정보 수집·이용, 필수) / `AGE_14`(만 14세 이상 확인, 필수) / `MARKETING`(마케팅 정보 수신, 선택) | 어떤 약관에 대한 동의인지 구분해요 |
| terms_version | VARCHAR(20) | NOT NULL | 예: `2026-12-01`. 최신 버전은 서버 코드 설정에 있어요 | 로그인할 때 최신 버전과 비교해, 바뀐 약관에 다시 동의받을 사람을 골라요 |
| agreed | BOOLEAN | NOT NULL | 동의(true) / 거부·철회(false). 필수 약관은 항상 true | 마케팅 수신을 켜고 끈 이력을 남겨요 |
| decided_at | DATETIME(6) | NOT NULL | 동의하거나 철회한 시각 | 언제 동의했는지 남기는 증빙이에요 |

- `CHECK (terms_type = 'MARKETING' OR agreed)` — 필수 약관은 동의 행만 있어요. 동의하지 않으면 가입할 수 없어요.
- **지금 상태 = 사용자·종류별 가장 최근 행**이에요. 인덱스 `(user_id, terms_type, decided_at DESC)`.
- 가입할 때 필수 3개와 마케팅(동의든 거부든) 1행씩 넣어요. 설정에서 마케팅 수신을 바꾸거나 바뀐 약관에 다시 동의하면 **새 행을 추가**하고, 지난 행은 고치거나 지우지 않아요. 그래서 "언제 어느 버전에 동의했고 언제 철회했는지"를 그대로 보여 줄 수 있어요.
- 마지막 행과 내용이 같으면 넣지 않아요. 버튼을 두 번 눌러도 한 행이에요.
- **만 14세 미만은 가입할 수 없어요 (v0.4 확정).** 가입 화면에서 만 14세 이상 확인(`AGE_14`)에 동의해야 다음으로 넘어가요. 보호자 동의 절차는 만들지 않아요.
- 01 명세의 `users.terms_agreed_at`은 이 테이블로 옮겨요.

#### `user_settings` — 사용자 설정 (1:1)

| 컬럼 | 타입 | 제약 | 설명 | 비고 |
|---|---|---|---|---|
| user_id | CHAR(36) | PK, FK → users | 가입할 때 기본값으로 같이 만들어요 | 설정이 누구 것인지 정하고, PK라서 사용자당 설정이 하나뿐이도록 보장해요 |
| training_setup | JSON | NOT NULL, 기본 `{}` | 폐관 수련·운기 조식별 **마지막 수련 환경** (아래 예시) | 다음 수련 준비 화면을 지난번 장소·배경음·볼륨·과목·일주향 표시·집중 시간으로 미리 채워 줘요 |
| version | INT | NOT NULL | 두 탭 동시 저장 방지 | 두 탭에서 설정을 동시에 저장해도 나중 저장이 앞의 변경을 몰래 덮지 않게 막아요 |
| updated_at | DATETIME(6) | NOT NULL |  | 설정이 마지막으로 바뀐 시각이에요 |

- **서버에 두는 이유 (v0.3 확정):** 모바일 웹과 PC를 오가도 같은 준비 화면이 나와요. 하루 목표는 날짜별 이력이 필요해서 `user_daily_goals`로 옮겼어요.
- `users`와 나눈 이유: 설정은 자주 바뀌고 항목이 늘어나요. `users`는 "누구인가"만 담아 두면 인증 코드가 설정 변경에 흔들리지 않아요.
- 화면이 다시 채워 주는 용도라 조회 조건으로 쓰지 않아서 JSON로 둬요. 서버는 저장할 때 아는 키만 남기고 값 범위를 검사해요. **카메라(`deviceId`)는 넣지 않아요** — 기기마다 다른 값이라 브라우저에 둬요.
- `subjectId`가 가리키는 과목이 지워졌으면 준비 화면은 "과목 선택"으로 비워요.

```json
{
  "SECLUSION": { "minutes": 50, "subjectId": "0193f3c1-…", "place": "CAVE", "sound": "RAIN", "volume": 35, "skyTime": "CYCLE", "incense": true },
  "BREATHING": { "subjectId": null, "place": "PLUM", "sound": "WIND", "volume": 35, "skyTime": "CLOCK" }
}
```

#### `user_daily_goals` — 하루 목표 이력 (v0.3 신규)

| 컬럼 | 타입 | 제약 | 설명 | 비고 |
|---|---|---|---|---|
| id | CHAR(36) | PK |  | 목표 이력 한 건을 가리키는 키예요 |
| user_id | CHAR(36) | FK → users, NOT NULL |  | 누구의 목표인지 정해요 |
| goal_minutes | SMALLINT | NOT NULL, CHECK 60~1440 | 하루 순공 목표(분). 설정 "하루 순공 목표". **하루 최소 1시간** (v0.6 확정) | 수련 현황판의 "오늘 목표"와 통계의 목표선·달성 여부 계산 기준이에요 |
| effective_from | DATE | NOT NULL | 이 목표가 적용되기 시작한 날 (한국 날짜) | 어느 날짜에 어떤 목표가 걸려 있었는지 찾는 기준이에요 |
| created_at / updated_at | DATETIME(6) | NOT NULL |  | 처음 정한 시각과 같은 날 다시 바꾼 시각이에요 |

- `UNIQUE (user_id, effective_from)`
- **지난날은 그때의 목표로 판단해요 (v0.3 확정).** 어느 날의 목표 = 그날 이전(그날 포함)에 시작된 행 중 가장 늦은 것이에요.
  ```sql
  SELECT goal_minutes FROM user_daily_goals
  WHERE user_id = :userId AND effective_from <= :day
  ORDER BY effective_from DESC LIMIT 1;
  ```
- 설정에서 목표를 바꾸면 **오늘 날짜 행을 넣거나 고쳐요**(upsert). 오늘 목표는 바로 바뀌고, 어제까지의 달성 여부는 그대로예요. 지난 날짜의 목표는 고칠 수 없어요.
- 가입할 때 기본 120분으로 가입일 행을 하나 만들어요.

---

### 4-2. 분류 (과목 · 시험)

```mermaid
erDiagram
    users ||--o{ subjects : "소유"
    users ||--o{ exams : "소유"
    exams ||--o{ exam_subjects : "시험의 과목"
    subjects ||--o{ exam_subjects : "과목의 시험"
    qualification_schedules |o--o{ exams : "공공데이터 회차"
    subjects {
        char(36) id PK
        char(36) user_id FK
        varchar name "사용자 안에서 UNIQUE"
        varchar color_key "PINE, CRIMSON, SAND, INK"
        int sort_order
        datetime(6) created_at
        datetime(6) updated_at
    }
    exams {
        char(36) id PK
        char(36) user_id FK
        varchar name "정보처리기사"
        date exam_date "한국 날짜"
        char(36) qualification_schedule_id FK "공공데이터에서 추가 (v0.7)"
        datetime(6) created_at
        datetime(6) updated_at
        datetime(6) deleted_at
    }
    exam_subjects {
        char(36) exam_id PK, FK
        char(36) subject_id PK, FK
        datetime(6) created_at
    }
    qualification_schedules {
        char(36) id PK
        varchar jm_code "종목 코드"
        varchar jm_name "정보처리기사"
        smallint exam_year
        varchar round_name "2027년 정기 기사 1회"
        varchar exam_kind "WRITTEN, PRACTICAL"
        date exam_starts_on
        datetime(6) fetched_at "24시간 캐시"
    }
```

#### `subjects` — 과목 (M03)

| 컬럼 | 타입 | 제약 | 설명 | 비고 |
|---|---|---|---|---|
| id | CHAR(36) | PK |  | 계획·시험·수련 기록이 과목을 가리킬 때 쓰는 키예요. 이름이 바뀌어도 연결이 유지돼요 |
| user_id | CHAR(36) | FK → users, NOT NULL |  | 과목의 주인이에요. 내 과목만 조회·수정하게 하는 권한 검사 기준이에요 |
| name | VARCHAR(40) | NOT NULL | 대소문자를 구분해요. 앞뒤 공백만 지워요. 화면 입력칸도 40자로 맞춰요 | 수련 준비·계획·수련록·통계에 표시되는 과목 이름이에요 |
| color_key | VARCHAR(10) | NOT NULL, 기본 `PINE` | `PINE`(청록) / `CRIMSON`(적갈) / `SAND`(황토) / `INK`(남색) | 통계 그래프와 과목 배지의 색을 정해요 |
| sort_order | INT | NOT NULL, 기본 0 | 과목 관리 화면 순서 | 과목 목록과 선택지에서 보여 줄 순서를 정해요 |
| created_at / updated_at | DATETIME(6) | NOT NULL |  | 과목을 만든 시각과 마지막으로 이름·색을 바꾼 시각이에요 |

- `UNIQUE (user_id, name)` — 한 사용자 안에서 이름이 겹치면 안 돼요. "DB"와 "db"는 다른 과목이에요 (v0.3 확정).
- **목록에 없는 이름은 서버가 과목을 만들어요 (v0.3 확정).** 계획 편집·수련 준비·수련록 수정의 과목 칸은 "선택하거나 새로 입력"이에요. 새 이름이 오면 같은 트랜잭션에서
  사용자 행을 먼저 잠그고 이름으로 조회한 뒤, 없으면 INSERT 해요. 두 탭에서 같은 새 이름을 동시에 보내도 과목이 하나만 생겨요. 색은 기본값, 순서는 맨 뒤예요.
- **개수 한도:** 화면에는 한도가 없어요. 서버가 과목 **1,000개**에서 막아요(422 `SUBJECT_LIMIT`). 비정상 요청으로 행이 끝없이 늘어나는 것만 막는 안전장치예요.
- **"자유 수련"은 행을 만들지 않아요.** 세션의 `subject_id = NULL`이 자유 수련이에요. 통계에서 NULL을 "자유 수련"으로 묶어요.
- **이름을 바꾸면** 계획·기록이 FK로 같은 행을 보므로 자동으로 바뀐 이름이 보여요.
- **삭제하면 모든 곳에서 사라져요 (v0.3 확정).** 화면이 "이 과목이 모든 기록과 통계에서 사라져요" 확인 창을 띄운 뒤 행을 **정말 지워요**(하드 삭제). 같은 이름으로 다시 만들면 새 과목이라 통계가 0부터 시작해요.
  - 지난 수련 기록·계획·반복 규칙의 과목은 DB가 비워요(`ON DELETE SET NULL`). 그래서 그 기록들은 과목 없음, 곧 "자유 수련"으로 보여요. 순공과 내공은 그대로예요.
  - 시험 연결(`exam_subjects`)은 DB가 같이 지워요(`ON DELETE CASCADE`).
  - 마지막 수련 환경(`training_setup`)에 남은 과목 id는 준비 화면이 무시해요.
- **v0.2와 달라진 점:** v0.2는 지운 과목을 숨기기만 하고(soft delete) 지난 기록에는 이름을 계속 보여 줬어요. 팀 결정으로 "흔적 없이 사라지기"가 됐고, 숨긴 행을 남길 이유가 없어서 `deleted_at`을 뺐어요.
- **`color_key`를 서버에 두는 이유:** 과목 관리 화면의 "표시 색상"에서 사용자가 직접 고르는 값이에요. 브라우저에만 저장하면 다른 PC·휴대폰에서 열었을 때 색이 기본값으로 돌아가요. (v0.2 팀 확정)

#### `exams` — 시험 · 비무 D-Day (M07)

| 컬럼 | 타입 | 제약 | 설명 | 비고 |
|---|---|---|---|---|
| id | CHAR(36) | PK |  | 계획·수련 기록이 시험을 가리킬 때 쓰는 키예요 |
| user_id | CHAR(36) | FK → users, NOT NULL |  | 시험의 주인이에요. 내 시험만 조회하게 하는 기준이에요 |
| name | VARCHAR(40) | NOT NULL | 실제 시험 이름 | "다가오는 시험"과 D-Day 배지에 표시되는 이름이에요 |
| exam_date | DATE | NOT NULL | 한국 날짜 | D-Day 계산의 기준이고, "다가오는 시험" 정렬 순서와 자동으로 사라지는 날을 정해요 |
| created_at / updated_at | DATETIME(6) | NOT NULL |  | 시험 등록·수정 시각이에요 |
| deleted_at | DATETIME(6) | NULL |  | 값이 있으면 "다가오는 시험"에서 숨기고, 지난 기록의 시험 표시는 유지해요 |
| qualification_schedule_id | CHAR(36) | FK → qualification_schedules, NULL, `ON DELETE SET NULL` | 국가자격 시험일정에서 [+ 내 시험]으로 추가했으면 그 회차 (v0.7) | 같은 회차를 두 번 추가하지 못하게 막고, 시험 탭에 "공공데이터" 표시를 해요 |
| live_qualification_key | VARCHAR(73) | 생성 컬럼, UNIQUE | 지우지 않은 공공데이터 시험이면 `user_id:회차 id`, 나머지는 NULL (v0.7) | 같은 회차 중복 추가를 DB가 막아요 → 409 `EXAM_ALREADY_ADDED` |

- D-Day는 저장하지 않고 계산해요: `DATEDIFF(exam_date, :today)` (한국 날짜) → 1이면 D-1, 0이면 D-Day.
- **시험일 다음 날 자동으로 사라져요 (v0.3 확정).** "다가오는 시험"과 시험 선택지는 `exam_date >= 오늘`만 보여 줘요. 상태 컬럼이나 배치 없이 조회 조건으로 처리해서, 서버가 멈춰 있었어도 틀리지 않아요. 지난 시험을 연결한 계획·기록은 시험 이름을 계속 보여 줘요.
- 인덱스: `(user_id, deleted_at, exam_date)` — "다가오는 시험" 조회용.
- v0.2의 `subject_id`(과목 하나)는 `exam_subjects`(과목 여러 개)로 옮겼어요.
- 시험은 과목과 달리 **숨기기만** 해요(`deleted_at`). 지난 세션·계획이 `exam_id`로 이 행을 가리켜서, 지워도 지난 기록에는 시험 이름이 남아요.
- **공공데이터에서 추가 (v0.7):** 이름은 "종목 + 회차 + 필기/실기", 날짜는 시험 시작일로 채워요. 추가한 뒤에는 직접 만든 시험과 똑같이 고치고 지울 수 있어요. 지우면 같은 회차를 다시 추가할 수 있어요.

#### `exam_subjects` — 시험 × 과목 연결 (v0.3 신규)

| 컬럼 | 타입 | 제약 | 설명 | 비고 |
|---|---|---|---|---|
| exam_id | CHAR(36) | PK, FK → exams |  | 어느 시험의 과목인지 정해요 |
| subject_id | CHAR(36) | PK, FK → subjects |  | 시험에 포함된 과목이에요 |
| created_at | DATETIME(6) | NOT NULL |  | 연결한 시각이에요 |

- **시험 하나에 과목 여러 개 (v0.3 확정).** 예: 정보처리기사 → 데이터베이스, 소프트웨어 설계, 프로그래밍 언어. 과목이 없는 시험도 돼요.
- PK가 `(exam_id, subject_id)`라 같은 과목을 두 번 연결할 수 없어요. 같은 사용자의 시험·과목끼리만 연결되게 서버가 검사해요.
- 연결만 담는 행이라 soft delete 없이 바로 지워요. 시험이나 과목을 지우면 연결도 같이 지워져요(`ON DELETE CASCADE`). 과목별 시험 찾기용 인덱스 `(subject_id)`.
- 시험·과목 연결은 MyBatis에서 `exam_subjects`를 직접 조회하고 두 컬럼의 복합 키로 저장해요.

#### `qualification_schedules` — 국가자격 시험일정 캐시 (v0.7 신규)

| 컬럼 | 타입 | 제약 | 설명 | 비고 |
|---|---|---|---|---|
| id | CHAR(36) | PK |  | 내 시험이 회차를 가리키는 키예요 |
| jm_code | VARCHAR(10) | NOT NULL | 공공데이터 종목 코드(`jmCd`) | 같은 종목을 이름이 아니라 코드로 묶어요 |
| jm_name | VARCHAR(60) | NOT NULL | 종목 이름 (정보처리기사) | 조회 창 검색어와 시험 이름에 써요 |
| exam_year | SMALLINT | NOT NULL | 시행 연도 | 연도 선택(올해·내년) 조회 조건이에요 |
| round_name | VARCHAR(40) | NOT NULL | 회차 이름 (2027년 정기 기사 1회) | 회차 카드 제목과 시험 이름에 써요 |
| exam_kind | VARCHAR(10) | NOT NULL | `WRITTEN`(필기) / `PRACTICAL`(실기) | 회차 카드의 필기·실기 줄이에요 |
| apply_starts_on / apply_ends_on | DATE | NOT NULL | 원서 접수 기간 (한국 날짜) | 회차 카드에 보여요 |
| exam_starts_on / exam_ends_on | DATE | NOT NULL | 시험 기간 | 내 시험의 날짜는 시작일이에요 |
| result_on | DATE | NULL | 합격 발표일 | 회차 카드에 보여요 |
| fetched_at | DATETIME(6) | NOT NULL | 공공데이터에서 받은 시각 | 24시간이 지나면 다시 받아요 |
| created_at / updated_at | DATETIME(6) | NOT NULL |  | 처음 받은 시각과 마지막으로 갱신한 시각이에요 |

- `UNIQUE (jm_code, exam_year, round_name, exam_kind)` — 같은 회차를 다시 받으면 덮어써요(UPSERT). 행 id가 그대로라 내 시험 연결이 유지돼요.
- `CHECK (apply_ends_on >= apply_starts_on AND exam_ends_on >= exam_starts_on)` · 인덱스 `(jm_name, exam_year)` — 종목 이름 검색
- **사용자 소유가 아니에요.** 모두가 같이 보는 공용 캐시라 `user_id`가 없고, 탈퇴 정리 대상도 아니에요.
- 서비스 키는 서버 설정(`app.public-data.service-key`)에만 둬요. 공공데이터가 실패하면 마지막 캐시로 답하고, 캐시도 없으면 502 `PUBLIC_DATA_UNAVAILABLE`이에요.

---

### 4-3. 계획

```mermaid
erDiagram
    users ||--o{ plan_series : "소유"
    users ||--o{ plans : "소유"
    plan_series |o--o{ plans : "반복으로 만든 날짜별 계획"
    subjects |o--o{ plan_series : "과목"
    exams |o--o{ plan_series : "비무"
    subjects |o--o{ plans : "과목"
    exams |o--o{ plans : "비무"
    plans |o--o{ focus_sessions : "계획에서 시작"
    focus_sessions |o--o{ plans : "밀어낸 계획"
    plan_series {
        char(36) id PK
        char(36) user_id FK
        char(36) subject_id FK "NULL 가능"
        char(36) exam_id FK "NULL 가능"
        varchar title
        varchar color_key "계획 색"
        smallint start_minute "0~1439"
        smallint duration_minutes "자정 넘김 가능"
        smallint target_minutes
        varchar repeat_type "DAILY, WEEKLY"
        json weekdays "요일 배열 1=월"
        date starts_on
        date ends_on "필수, 최대 1년"
        int version
        datetime(6) created_at
        datetime(6) updated_at
        datetime(6) deleted_at
    }
    plans {
        char(36) id PK
        char(36) user_id FK
        char(36) series_id FK "반복에서 만들었으면"
        date occurrence_date "반복상 원래 날짜"
        boolean detached "이 날만 따로 고침"
        char(36) subject_id FK "NULL 가능"
        char(36) exam_id FK "NULL 가능"
        varchar title "할 일"
        varchar color_key "계획 색"
        datetime(6) starts_at
        datetime(6) ends_at "다음 날 가능"
        smallint target_minutes "목표 순공"
        char(36) pushed_by_session_id FK "이 계획을 민 수련"
        int version
        datetime(6) created_at
        datetime(6) updated_at
        datetime(6) deleted_at
    }
    users ||--o{ study_curricula : "학습 에이전트"
    study_curricula |o--o{ plans : "수련 일정에 담기"
    study_curricula {
        char(36) id PK
        char(36) user_id FK
        varchar field "CERTIFICATE, LANGUAGE ..."
        varchar target
        varchar job
        date starts_on
        json slots "칠한 칸"
        json result "커리큘럼·자료"
        varchar generator "LLM, RULE"
        datetime(6) applied_at
    }
```

화면에서는 **수련 일정**의 한 칸이 `plans` 한 행이에요("계획 추가" 폼으로 만들어요). 반복 계획은 규칙(`plan_series`)을 저장하고, 그 규칙으로 **종료일까지의 날짜별 칸을 한 번에 만들어요.** 계획 없이 한 수련은 `plans` 행이 아니라 세션 그대로 일정표에 칸으로 보여요.

#### `plan_series` — 반복 계획 규칙 (v0.3 신규)

| 컬럼 | 타입 | 제약 | 설명 | 비고 |
|---|---|---|---|---|
| id | CHAR(36) | PK |  | 이 규칙으로 만든 날짜별 계획이 가리키는 키예요 |
| user_id | CHAR(36) | FK → users, NOT NULL |  | 규칙의 주인이에요 |
| title | VARCHAR(100) | NOT NULL | 반복으로 만들 계획의 이름 | 날짜별 계획을 만들 때 복사돼요 |
| subject_id | CHAR(36) | FK → subjects, NULL | 과목을 지우면 NULL | 날짜별 계획의 과목으로 복사돼요 |
| exam_id | CHAR(36) | FK → exams, NULL |  | 날짜별 계획의 시험으로 복사돼요 |
| color_key | VARCHAR(10) | NOT NULL | 계획 색 (5장 `PlanColor`) | 날짜별 계획의 칸 색으로 복사돼요 |
| start_minute | SMALLINT | NOT NULL, CHECK 0~1439 | 하루 중 시작 분 (23:00 → 1380) | 날짜별 계획의 시작 시각을 만들어요 |
| duration_minutes | SMALLINT | NOT NULL, CHECK 1~1440 | 길이(분). 시작 + 길이가 1440을 넘으면 다음 날로 이어져요 | 날짜별 계획의 끝 시각을 만들어요 |
| target_minutes | SMALLINT | NOT NULL | 목표 순공 (길이 이하) | 날짜별 계획의 목표 순공으로 복사돼요 |
| repeat_type | VARCHAR(10) | NOT NULL | `DAILY`(매일) / `WEEKLY`(고른 요일) | 어느 날짜에 계획을 만들지 정해요 |
| weekdays | JSON | NULL | `DAILY`는 SQL NULL, `WEEKLY`는 요일 배열 (1=월 … 7=일). 월·수·금 = `[1,3,5]` | 주마다 어느 요일에 만들지 정해요 |
| starts_on | DATE | NOT NULL | 반복 시작일 | 이 날부터 계획을 만들어요 |
| ends_on | DATE | NOT NULL | 반복 종료일. **꼭 정해요** (v0.3 확정). 시작일부터 최대 1년 (v0.4 확정) | 이 날까지 날짜별 계획을 만들어요 |
| version | INT | NOT NULL |  | 두 탭에서 같은 규칙을 동시에 고칠 때 덮어쓰기를 막아요 |
| created_at / updated_at | DATETIME(6) | NOT NULL |  | 규칙 등록·수정 시각이에요 |
| deleted_at | DATETIME(6) | NULL | 반복 그만하기 | 값이 있으면 더 만들지 않아요. 이미 지난 계획은 그대로 남아요 |

- `CHECK`는 `DAILY`에 SQL NULL만 허용해요. `WEEKLY`에는 길이 1~7의 JSON 배열만 허용하고, `JSON_CONTAINS`로 값이 정수 1~7의 범위에 있는지 검사해요.
- `CHECK (target_minutes BETWEEN 1 AND duration_minutes)` · `CHECK (ends_on >= starts_on AND ends_on <= TIMESTAMPADD(DAY, 365, starts_on))`
- **왜 날짜별 행을 미리 만드나:** 규칙만 저장하고 화면에서 펼치면 겹침 검사, "이 날만 고치기·지우기", 계획에서 수련 시작을 모두 규칙과 예외로 따로 계산해야 해요. 행으로 만들어 두면 반복 계획도 일반 계획과 똑같이 다뤄져요.
- 규칙을 저장할 때 **종료일까지의** `plans` 행을 같은 트랜잭션에서 한 번에 만들어요. 종료일이 필수이고 최대 1년이라, 매일 반복이어도 366행을 넘지 않아요. 새벽 작업이 필요 없어서 작업이 멈춰 계획이 비는 일도 없어요.
- **이미 있는 계획과 겹치는 날은 건너뛰고**, 건너뛴 날짜를 저장 결과로 알려 줘요 (v0.3 확정).
- **"이 날만 고치기"**는 그 행만 고치고 `detached = true`로 표시해요. **"이후 모두 고치기"**는 규칙을 고쳐요 (v0.3 확정).
- **규칙을 고치면** 내일 이후의, 따로 고치지 않은(`detached = false`), 아직 수련하지 않은 행만 새 규칙으로 다시 만들어요. 지난 계획과 이미 수련한 계획은 그대로예요.
- **지우기는 "이 날만 지우기"만 있어요 (v0.6 확정).** 반복 전체를 한 번에 지우는 버튼은 없어요. 지난 날 계획과 이미 수련한 계획은 지울 수 없어요.
- **반복을 일찍 끝내려면** "이후 모두 고치기"에서 종료일을 앞당겨요. 새 종료일 뒤의, 아직 수련하지 않은 행을 지워요(soft delete).

#### `plans` — 수련 일정의 계획 한 칸 (M06)

| 컬럼 | 타입 | 제약 | 설명 | 비고 |
|---|---|---|---|---|
| id | CHAR(36) | PK |  | 수련 세션이 "어느 계획에서 시작했는지" 가리킬 때 쓰는 키예요 |
| user_id | CHAR(36) | FK → users, NOT NULL |  | 계획의 주인이에요. 내 일정만 조회·수정하게 하는 기준이에요 |
| series_id | CHAR(36) | FK → plan_series, NULL | 반복 계획에서 만들어졌으면 연결 | 규칙을 고칠 때 다시 만들 대상을 찾아요 |
| occurrence_date | DATE | NULL | 반복 규칙상 원래 날짜. `series_id`가 있으면 필수 | 같은 날 행이 두 번 생기지 않게 하고, 지운 날을 다시 만들지 않게 해요 |
| detached | BOOLEAN | NOT NULL, 기본 false | 반복 계획 중 **이 날만** 따로 고쳤는지 | 규칙을 고쳐도 이 날은 덮어쓰지 않아요 |
| subject_id | CHAR(36) | FK → subjects, NULL | 과목을 지우면 NULL | 계획에서 수련을 시작할 때 과목을 자동으로 채워 줘요 |
| exam_id | CHAR(36) | FK → exams, NULL |  | 어느 시험 대비 계획인지 연결해요. 계획에서 시작한 세션에도 이어져요 |
| title | VARCHAR(100) | NOT NULL | 할 일 이름 | 수련 일정·오늘 할 일에 보이는 이름이에요. 세션을 시작하면 세션 이름으로 복사돼요 |
| color_key | VARCHAR(10) | NOT NULL | 계획 색 (5장 `PlanColor`) | 수련 일정 칸과 오늘 할 일의 색을 정해요 |
| starts_at | DATETIME(6) | NOT NULL | 시작 시각 | 일정표 칸의 시작 위치, "현재 일정" 판단, 겹침 검사에 써요 |
| ends_at | DATETIME(6) | NOT NULL | 끝 시각. **다음 날이어도 돼요** (23:00 ~ 다음 날 01:50) | 칸의 끝 위치, 겹침 검사, 빈 시간 제안에 써요 |
| target_minutes | SMALLINT | NOT NULL | 계획 시간 안에서 채울 목표 순공 | 계획에서 시작한 폐관 수련의 집중 목표 시간이 돼요 |
| curriculum_id | CHAR(36) | FK → study_curricula, NULL, `ON DELETE SET NULL` | 학습 에이전트에서 [수련 일정에 담기]로 만든 계획이면 그 커리큘럼 (v0.7) | 에이전트가 만든 계획을 골라 보여 주고, 다시 담을 때 이미 담은 칸을 알아봐요 |
| pushed_by_session_id | CHAR(36) | FK → focus_sessions, NULL | 출관할 때 이 계획을 뒤로 민 수련. 밀린 적 없으면 NULL | 일정표에 "수련 때문에 밀렸어요" 표시를 하고, 밀림 문의를 확인할 때 써요 |
| version | INT | NOT NULL |  | 두 탭에서 같은 계획을 동시에 고칠 때 덮어쓰기를 막아요 |
| created_at / updated_at | DATETIME(6) | NOT NULL |  | 계획 등록·수정 시각이에요 |
| deleted_at | DATETIME(6) | NULL | 지워도 그 계획에서 시작한 기록은 계획 이름을 유지해요 | 값이 있으면 일정에서 숨기고, 이 계획에서 시작한 기록의 연결은 유지해요 |

- `CHECK (ends_at > starts_at AND ends_at <= TIMESTAMPADD(HOUR, 24, starts_at))`
- `CHECK (target_minutes >= 1 AND TIMESTAMPADD(MINUTE, target_minutes, starts_at) <= ends_at)` — 프론트 "목표 순공은 일정 시간 안에서" 검사와 같아요.
- `CHECK ((series_id IS NULL) = (occurrence_date IS NULL))`
- `UNIQUE (series_id, occurrence_date)` — **지운 행도 포함해서** 걸어요. 그래야 규칙을 고쳐 날짜별 행을 다시 만들 때 이 날만 지운 계획이 되살아나지 않고, 같은 날 행이 두 번 생기지 않아요.
- **겹침 금지 (v0.3 확정, 계획 기능 구현 시):** 단건 생성·수정, 반복 일정 전개·수정, 삭제, 출관 시 계획 이동은 같은 사용자에 대해 직렬화해요.
  - 쓰기 트랜잭션에서 일반 조회보다 먼저 `SELECT id FROM users WHERE id = :userId FOR UPDATE`로 소유자 행을 잠가요. InnoDB의 기본 격리 수준에서는 첫 일반 조회가 읽기 스냅샷을 만들어요. [InnoDB 트랜잭션 격리 수준](https://dev.mysql.com/doc/refman/8.4/en/innodb-transaction-isolation-levels.html)
  - 잠금을 잡은 뒤 같은 트랜잭션에서 삭제되지 않은 계획과 후보를 비교해요. 겹침 조건은 `starts_at < :to AND ends_at > :from`이에요. 범위는 `[시작, 끝)`이라 14:00~15:00과 15:00~16:00은 겹치지 않아요.
- **자정을 넘는 계획 (v0.3 확정):** 시작·끝을 시각으로 저장해서 23:00~01:50이 그대로 들어가요. 화면은 끝이 시작보다 이르면 다음 날로 봐요. 일정표는 "그날 0시~다음 날 0시와 겹치는 계획"을 보여 줘서, 이 계획은 3일 칸과 4일 칸에 이어서 보여요.
  ```sql
  -- :from, :to = 한국 시간의 날짜 경계를 UTC로 변환한 값
  SELECT * FROM plans
  WHERE user_id = :userId AND deleted_at IS NULL
    AND starts_at < :to AND ends_at > :from
  ORDER BY starts_at;
  ```
  인덱스 `(user_id, deleted_at, starts_at, ends_at)`가 일정 조회와 겹침 검사에 쓰여요.
- **자유롭게 고쳐요 (v0.3 확정):** 지난 날짜에 계획 만들기, 이미 수련한 계획 고치기를 막지 않아요. 겹침만 막아요.
- **계획 완료 기능은 없어요 (v0.6 확정).** 완료 버튼도, 목표 순공을 채우면 자동 완료하는 것도 없어요. 계획은 실제 순공 / 목표 순공만 보여 줘요. v0.5의 `completed_at`을 뺐어요.
- 화면의 상태(`수련 중` / `현재 일정` / `예정` / `지난 일정`)는 **저장하지 않고 계산**해요. `수련 중`은 "이 계획의 ACTIVE 세션이 있는가"예요.
- 연무장 "오늘 할 일"은 오늘 계획 중 **끝 시각이 지나지 않은 것**이에요 (v0.6 확정).
- 계획의 실제 순공 = 그 계획에서 시작한 수련의 합 = `SUM(focus_sessions.focus_seconds) WHERE plan_id = ? AND status = 'ENDED'`예요 (v0.3 확정). 한 계획에서 여러 번 수련해도 돼요.

**실제 수련이 계획을 밀어내요 (v0.3 확정)**

출관할 때 수련한 시간 `[started_at, ended_at)`이 일정표를 차지하고, 그 시간과 겹치는 계획은 뒤로 밀려요. 같은 트랜잭션에서 아래 순서로 처리해요.

1. 밀 대상: 이 수련의 `[시작, 끝)`과 겹치는 계획이에요. **이 수련을 시작한 계획 자신과 이미 수련한 계획(그 계획으로 끝난 세션이 있음)은 움직이지 않아요** (v0.6, 완료 기능을 빼면서 바꿈).
2. 커서 = 수련이 끝난 시각. 대상 계획을 시작 시각 순으로 하나씩, 길이는 그대로 두고 커서에서 시작하게 옮겨요. 옮긴 계획의 끝이 새 커서예요.
3. 옮긴 뒤 다음 계획과 또 겹치면 그 계획도 이어서 밀어요(연쇄). 움직이지 않는 계획이 자리에 있으면 그 뒤로 넘겨요. 겹치지 않는 계획을 만나면 멈춰요.
4. 옮긴 계획에는 `pushed_by_session_id`를 채우고, 반복 계획이면 `detached = true`로 표시해요. 계획은 자정을 넘을 수 있어서 밀린 계획이 다음 날로 넘어가도 그대로 둬요.
5. 소유자 행을 잠근 상태에서 이동 대상의 변경 후 구간과 움직이지 않는 구간을 함께 검사해요. 최종 배치가 유효하면 모든 변경을 같은 트랜잭션에 저장하고, 중간에 실패하면 전체를 롤백해요.

계획 없이 한 수련(`plan_id IS NULL`)은 `plans` 행을 만들지 않고, 일정표가 그날의 끝난 세션을 함께 그려요. 세션은 한 번에 하나만 진행되니 세션끼리는 겹치지 않아요.
- v0.2의 "날짜 + 하루 중 분(0~1440)"은 자정을 넘을 수 없어서 시각으로 바꿨어요. 한국 시간 고정이라 시각으로 저장해도 "벽시계 시각"이 바뀔 일이 없어요.

#### `study_curricula` — 학습 에이전트 커리큘럼 (v0.7 신규)

| 컬럼 | 타입 | 제약 | 설명 | 비고 |
|---|---|---|---|---|
| id | CHAR(36) | PK |  | 수련 일정에 담은 계획이 가리키는 키예요 |
| user_id | CHAR(36) | FK → users, NOT NULL |  | 내 커리큘럼만 보게 하는 기준이에요 |
| field | VARCHAR(12) | NOT NULL | `CERTIFICATE`(자격증) / `LANGUAGE`(어학) / `SELF_GROWTH`(자기계발) / `NCS` | 첫째 두루마리 답이에요 |
| target | VARCHAR(40) | NOT NULL | 시험 종류 (정보처리기사, 토익 …) | 둘째 두루마리 답, 계획 제목에 들어가요 |
| job | VARCHAR(14) | NOT NULL | `STUDENT` / `JOB_SEEKER` / `EMPLOYEE` / `CAREER_CHANGE` | 둘째 두루마리 답이에요 |
| starts_on | DATE | NOT NULL | 시작일 (한국 날짜) | 커리큘럼은 이 날부터 **최대 7일**이에요 |
| slots | JSON | NOT NULL, 배열 1~168칸 | 칠한 칸 `[{"weekday":1,"hour":20}, …]` | 셋째 두루마리 답(주 순공 투자 시간)이에요 |
| result | JSON | NOT NULL, 객체 | `{"sessions":[{"date","start","end","kind","title"}],"materials":[{"type","title","url"}]}` | 마지막 두루마리 화면과 [수련 일정에 담기]가 읽어요 |
| generator | VARCHAR(10) | NOT NULL | `LLM` / `RULE`(장애·형식 오류 때 규칙 기반) | LLM이면 `model` 필수 |
| model | VARCHAR(40) | NULL | LLM 모델 이름 | 결과 품질 문의 때 확인해요 |
| applied_at | DATETIME(6) | NULL | 수련 일정에 담은 시각 | 두 번 담기를 안내해요 |
| created_at | DATETIME(6) | NOT NULL |  | 내 커리큘럼 최신순 |

- **담기:** `result.sessions`의 칸마다 `plans`를 만들어요. 계획 쓰기와 같은 사용자 행 잠금에서 겹침을 검사하고, 겹치는 칸은 건너뛰고 알려 줘요 (4-3 겹침 금지).
- 학습자료 링크는 허용 도메인만 저장해요(youtube.com · q-net.or.kr 등). 사용자 데이터라 탈퇴 정리 대상이에요.

---

### 4-4. 수련 세션 (폐관 수련 · 운기 조식)

```mermaid
erDiagram
    focus_sessions ||--o{ session_events : "원본 이벤트"
    focus_sessions ||--o{ focus_segments : "계산된 구간"
    focus_sessions {
        char(36) id PK
        char(36) user_id FK
        int round_no "사용자별 회차"
        char(36) client_key "입관 요청 멱등 키"
        varchar kind "SECLUSION, BREATHING"
        varchar title "수련 이름"
        char(36) subject_id FK "NULL이면 자유 수련"
        char(36) exam_id FK
        char(36) plan_id FK
        int target_seconds "폐관만, 운기는 NULL"
        varchar place_code "수련 장소"
        varchar current_state "FOCUS, AWAY, UNKNOWN, PAUSED"
        datetime(6) state_changed_at "현재 상태 시작"
        varchar status "ACTIVE, ENDED, DISCARDED"
        varchar end_reason "USER, PAUSE_TIMEOUT, CONNECTION_LOST"
        varchar client_app_version "프론트 빌드"
        varchar client_platform "PC_WEB, MOBILE_WEB"
        varchar client_device_id "시작한 기기"
        datetime(6) started_at
        datetime(6) ended_at
        datetime(6) last_seen_at "서버가 마지막으로 받은 시각"
        int focus_seconds "순공"
        int away_seconds
        int unknown_seconds
        int paused_seconds
        int away_count
        int overflow_seconds "목표 넘긴 순공, DB가 계산"
        smallint focus_rate "집중률 0~100, DB가 계산"
        smallint calc_version "계산기 버전"
        datetime(6) calculated_at
        int version
        datetime(6) created_at
        datetime(6) updated_at
    }
    session_events {
        char(36) id PK
        char(36) session_id FK
        char(36) event_id "프론트가 만든 ID"
        int seq "세션 안 순번"
        varchar type "START, FOCUS, AWAY ..."
        varchar source "USER, AI, SYSTEM, RECOVERY"
        varchar reason "UNKNOWN, PAUSE 사유"
        datetime(6) occurred_at "프론트 시계"
        json payload "AI 진단값, 이미지 금지"
        datetime(6) created_at "서버가 받은 시각"
    }
    focus_segments {
        char(36) id PK
        char(36) session_id FK
        int seq
        varchar state "FOCUS, AWAY, UNKNOWN, PAUSED"
        varchar reason "UNKNOWN 사유"
        datetime(6) started_at
        datetime(6) ended_at
        int seconds
    }
```

#### `focus_sessions` — 수련 한 회차 (02 명세 + 확장)

| 컬럼 | 타입 | 제약 | 설명 | 비고 |
|---|---|---|---|---|
| id | CHAR(36) | PK |  | 이벤트·구간·보상이 모두 이 세션을 가리키는 키예요. 수련 상세 주소에 써도 순번이 드러나지 않아요 |
| user_id | CHAR(36) | FK → users, NOT NULL |  | 다른 사람이 접근하면 404를 주는 권한 검사와 "진행 중 세션 1개" 제약의 기준이에요 |
| round_no | INT | NOT NULL | 사용자별 수련 회차 (1, 2, 3…). 화면의 "제 37회 수련" | 화면에 보여 줄 번호예요. 전체 순번이 아니라 서비스 규모가 드러나지 않아요 |
| client_key | CHAR(36) | NOT NULL | 프론트가 입관 버튼을 누를 때 만들어요. **시작 응답을 못 받아 재시도하면 같은 세션을 돌려줘요** | 입관 요청이 재시도돼도 세션이 두 개 생기지 않게 하는 멱등 키예요 |
| kind | VARCHAR(12) | NOT NULL | `SECLUSION`(폐관 수련, 목표 있음) / `BREATHING`(운기 조식, 목표 없음). **둘 다 카메라를 써요** | 목표 처리와 보상 배율(폐관 1.2배)을 나눠 적용해요 |
| title | VARCHAR(100) | NOT NULL | 수련 이름. 계획에서 시작하면 계획 이름을 복사해요 | 수련록·수련 상세·내공 내역에 보이는 이름이에요 |
| note | TEXT | NULL | 수련록에서 본인이 작성한 회차별 메모(최대 2,000자). 공백만 남으면 NULL | 퀘스트는 메모가 있는 종료 회차 수로 계산해요 |
| subject_id | CHAR(36) | FK → subjects, NULL | NULL = 자유 수련. 과목을 지우면 NULL이 돼요 | 과목별 통계와 기록 찾기 과목 필터의 기준이에요 |
| exam_id | CHAR(36) | FK → exams, NULL |  | 기록 찾기 시험 필터에 써요 |
| plan_id | CHAR(36) | FK → plans, NULL | 계획에서 시작했으면 연결 | 계획 옆에 실제 순공을 보여 주고, 출관할 때 "이미 수련한 계획"(밀지 않을 계획)을 가려요 |
| target_seconds | INT | NULL | 폐관 수련의 집중 목표 (1~180분). **목표에 닿아도 멈추지 않아요** | 목표 달성 안내, 달성률, 넘친 시간 계산의 기준이에요 |
| place_code | VARCHAR(20) | NOT NULL | 수련 장소 (5장 enum) | 수련 풍경(배경)을 다시 그릴 때 써요 |
| current_state | VARCHAR(10) | NOT NULL | **현재** 상태 (새로고침 복구용 캐시) | 새로고침 후 화면을 수련 중·일시정지·이탈 중 어느 상태로 복구할지 정해요 |
| state_changed_at | DATETIME(6) | NOT NULL | 현재 상태가 시작된 시각 (프론트 시계) | 일시정지 1시간 자동 종료 작업이 대상과 끝 시각을 찾아요 |
| status | VARCHAR(10) | NOT NULL | `ACTIVE` / `ENDED` / `DISCARDED`(1초 미만) | 진행 중 세션 찾기, 통계·보상 대상(ENDED만) 고르기, 이벤트를 더 받을지 판단에 써요 |
| active_user_id | CHAR(36) | 생성 컬럼, UNIQUE | `ACTIVE`이면 사용자 UUID, 나머지는 NULL | 사용자별 진행 중 세션을 하나로 제한해요 |
| end_reason | VARCHAR(16) | NULL | `USER`(출관) / `PAUSE_TIMEOUT`(일시정지 1시간 초과) / `CONNECTION_LOST`(연결이 끊긴 채 1시간) | 자동 종료된 세션을 골라 확인하고, 수련 상세에 "자동으로 끝났어요" 안내를 정해요 |
| client_app_version | VARCHAR(40) | NULL | 프론트 빌드 버전. **"버그 있던 버전으로 만든 세션만" 찾아 재계산할 때 써요** | 특정 프론트 배포에 버그가 있었을 때 영향받은 세션만 골라내요 |
| client_platform | VARCHAR(20) | NULL | `PC_WEB` / `MOBILE_WEB`. 시연은 모바일 웹이에요 | PC·모바일 중 어디서 생긴 문제인지 좁히는 데 써요 |
| client_device_id | VARCHAR(36) | NOT NULL | 수련을 시작한 기기 표시. 프론트가 처음 열 때 만들어 `localStorage`에 둔 UUID (v0.6) | **수련 중에는 다른 기기를 막아요.** 이벤트·이어하기 요청의 기기 표시가 다르면 409 `SESSION_ON_OTHER_DEVICE`. 다른 기기에서는 출관만 할 수 있어요 |
| started_at | DATETIME(6) | NOT NULL | 프론트 시계 기준 | 수련록 정렬·날짜 구분, 통계 기간 조회, 이벤트 시각 검증의 시작점이에요 |
| ended_at | DATETIME(6) | NULL |  | 수련 시간 표시, 마지막 구간의 끝, 출관이 이미 끝났는지 판단에 써요 |
| last_seen_at | DATETIME(6) | NOT NULL | 서버가 이 세션의 이벤트 묶음을 마지막으로 받은 시각 (**서버 시계**) | 2분 넘게 소식이 없던 시간을 순공에서 빼고, 1시간 넘게 끊긴 세션을 자동으로 끝내요 |
| focus_seconds | INT | NULL | 순공. 종료 시 확정 = FOCUS 구간 `seconds` 합. **목표를 넘긴 시간도 포함** | 수련록·통계·계획의 실제 순공·보상 계산이 모두 이 값을 써요 |
| away_seconds / unknown_seconds / paused_seconds | INT | NULL |  | 수련 상세의 이탈·판정 불가·일시정지 시간 표시에 쓰고, `focus_rate`(집중률)를 계산하는 재료예요 |
| away_count | INT | NULL |  | 수련 상세의 "자리 이탈 n회" 표시에 써요 |
| overflow_seconds | INT | NULL, 생성 컬럼(STORED) | **목표를 넘겨 더 한 순공** = max(순공 − 목표, 0). 폐관 수련만, 운기 조식은 NULL. **DB가 계산해요** | 수련 현황·수련 상세의 "넘친 시간" 표시에 써요 |
| focus_rate | SMALLINT | NULL, 생성 컬럼(STORED) | **집중률(%)** = `focus_seconds × 100 ÷ (focus + away + unknown)`, 소수점 내림. 일시정지 시간은 빼요. 진행 중이거나 분모가 0이면 NULL. **DB가 계산해요** | 수련록·수련 상세의 집중률 표시, 집중률 필터·정렬, 보상의 0.5배 판정에 써요 |
| calc_version | SMALLINT | NULL | 결과를 만든 계산기 버전. 계산 버그를 고치면 올려요 | 계산 버그를 고친 뒤 옛 계산기로 만든 세션만 골라 다시 계산해요 |
| calculated_at | DATETIME(6) | NULL | 마지막 계산 시각 | 재계산이 언제 반영됐는지 확인해요 |
| version | INT | NOT NULL | 이벤트 추가·출관·기록 수정 동시 처리 방지 | 이벤트 추가와 출관이 동시에 들어와도 상태와 결과가 꼬이지 않게 막아요 |
| created_at / updated_at | DATETIME(6) | NOT NULL |  | 서버에 처음 저장된 시각과 마지막 변경 시각이에요. `started_at`(프론트 시계)과 비교해 시계 오차를 확인해요 |

제약과 인덱스:

- `status = 'ACTIVE'`일 때만 `user_id`를 담는 생성 컬럼 `active_user_id`에 UNIQUE — **사용자당 진행 중 세션 1개.** 두 탭에서 동시에 입관해도 하나만 저장돼요 (409 `SESSION_ALREADY_ACTIVE`).
- **측정은 AI(카메라)만이에요 (v0.6 확정).** 수동 모드가 없어서 v0.5의 `mode` 컬럼과 `MODE_CHANGE` 이벤트를 뺐어요. 카메라를 연결해야 입관할 수 있고, 수련 중 카메라가 끊기면 `UNKNOWN`(`CAMERA_LOST`)이 되어 순공이 멈춰요.
- **다른 기기 차단 (v0.6 확정):** 진행 중 세션은 `client_device_id`가 같은 기기에서만 이벤트를 받고 이어할 수 있어요. 시작한 기기가 사라지면 다른 기기에서 출관하거나, 연결 없음 1시간 뒤 자동 종료돼요.
- `UNIQUE (user_id, client_key)` — 입관 재시도 멱등. 사용자 범위로 걸어서 남의 키와 부딪힐 일이 없어요.
- `UNIQUE (user_id, round_no)` — 회차는 입관할 때 `MAX(round_no) + 1`로 붙여요. 입관 트랜잭션이 먼저 소유자 행을 잠가 같은 사용자의 회차 배정을 직렬화해요.
- `CHECK ((kind = 'SECLUSION' AND target_seconds BETWEEN 60 AND 10800) OR (kind = 'BREATHING' AND target_seconds IS NULL))`
- `CHECK ((status = 'ACTIVE') = (ended_at IS NULL))` · `CHECK (ended_at IS NULL OR ended_at >= started_at)`
- `CHECK (status <> 'ENDED' OR (focus_seconds IS NOT NULL AND calc_version IS NOT NULL AND end_reason IS NOT NULL))` — 결과 없이 종료된 세션이 생기지 않게 해요.
- 인덱스: `(user_id, started_at DESC)` — 수련록·통계·기록 찾기 · `(plan_id)` · `(status, last_seen_at)` — 연결 끊김 정리 · `(status, current_state, state_changed_at)` — 일시정지 1시간 정리

**수련록 · 기록 찾기는 "요약 먼저, 누르면 상세" (v0.6 확정)**

한 번에 많은 기록을 내려보내지 않으려고 두 단계로 불러와요.

| 화면 | 1단계 (처음 열 때) | 2단계 (날짜를 누를 때) |
|---|---|---|
| 수련록 달력 | 그달의 **날짜별 요약** (날짜, 수련 수, 순공) | 그날 수련 목록 |
| 기록 찾기 | 조건에 맞는 **날짜 목록** (날짜, 맞는 수련 수, 순공) | 그날의 맞는 수련 목록 |

기록 찾기 조건:

| 조건 | 예 | 쿼리 |
|---|---|---|
| 연도·월 | 2026년 11월 / 2026년 **전체** | `started_at` 범위 (한국 날짜 → UTC로 바꿔서) |
| 과목 | 수학, "과목 없음 (자유 수련)" | `subject_id = ?` 또는 `subject_id IS NULL` |
| 시험 | 정보처리기사 필기 | `exam_id = ?` |
| 수련 방식 | 폐관 수련 / 운기 조식 | `kind = ?` |
| 수련 이름 | "모의고사"가 들어간 기록 | `LOWER(title) LIKE LOWER(:pattern)` |
| 영상 있음 | 이 기기에 타임랩스가 남은 기록 | **서버 조건 아님.** 프론트가 IndexedDB에 있는 날짜로 걸러요 |

```sql
-- 1단계: 날짜 목록 (월 '전체'면 10개씩 페이지)
SELECT DATE(CONVERT_TZ(s.started_at, '+00:00', '+09:00')) AS day,
       COUNT(*) AS sessions, SUM(s.focus_seconds) AS focus_seconds
FROM focus_sessions s
WHERE s.user_id = :userId AND s.status = 'ENDED'
  AND s.started_at >= :from AND s.started_at < :to   -- 연도·월
  /* AND 과목·시험·방식·이름 조건 */
GROUP BY day
ORDER BY day DESC            -- 최신순(기본) / ASC 오래된 순
LIMIT 10 OFFSET :offset;     -- 월을 고르면 LIMIT 없이 그달 전부(최대 31)
```

- 조건은 모두 AND예요. 대상은 `status = 'ENDED'`인 내 세션만이에요. 태그·측정 방식 조건은 없어요 (v0.6).
- 날짜 묶음은 **수련을 시작한 날** 기준이에요. 날짜를 누르면 같은 조건에 `day`를 더해 그날 목록을 불러와요.
- 모든 조건이 `user_id`로 먼저 좁혀져서 `(user_id, started_at DESC)` 인덱스 하나로 충분해요. 이름 검색도 한 사람의 기록 안에서만 찾아서 별도 인덱스가 없어요.

**순공은 끝난 수련만 세요 (v0.3 확정)**

- 수련 현황, 통계, 하루 목표 달성, 방 자리의 오늘 순공, 화산파 랭킹, 퀘스트 진행도 모두 `status = 'ENDED'`만 더해요. 진행 중인 수련은 출관(또는 자동 종료)할 때 한 번에 반영돼요.
- 수련록에서 이름·과목·시험·메모를 고칠 수 있어요. 종료한 수련당 메모 한 건을 두고, 비우면 메모만 지워요. 시간과 내공은 바뀌지 않아요. 수련 기록 삭제와 수정 이력 저장은 지원하지 않아요.

**목표를 넘겨도 이어가요 (v0.3 확정)**

- 폐관 수련이 목표에 닿으면 `GOAL_REACHED` 이벤트를 남기고 **안내 창만** 띄워요. 타이머는 멈추지 않고, 그 뒤 순공도 그대로 쌓여요.
- 넘친 시간은 생성 컬럼으로 DB가 계산해요. `focus_rate`와 같은 이유예요 (아래).

```sql
overflow_seconds INT GENERATED ALWAYS AS (
  CASE WHEN kind = 'SECLUSION' AND focus_seconds IS NOT NULL
       THEN GREATEST(focus_seconds - target_seconds, 0)
  END
) STORED
```

**일시정지는 최대 1시간 (v0.3 확정)**

- 일시정지가 1시간을 넘으면 서버 작업(매분)이 세션을 끝내요: `ended_at = state_changed_at`(일시정지를 시작한 시각), `end_reason = PAUSE_TIMEOUT`. 쉰 시간은 기록에 들어가지 않아요.
- 프론트도 같은 시각에 자동 종료 화면을 띄워요. 서버 작업이 늦게 돌아도 끝 시각은 같아요.

**전송 주기와 연결 끊김 (v0.3 확정)**

1. 프론트는 이벤트를 모아 **30초마다** 한 번에 보내요. 보낼 이벤트가 없어도 빈 묶음을 보내서 "아직 수련 중"을 알려요(하트비트).
2. 일시정지·재개·출관·화면 숨김(앱 전환, 화면 꺼짐)은 기다리지 않고 **바로** 보내요. 페이지가 닫힐 때는 `fetch(…, { keepalive: true })`로 보내요.
3. **온라인일 때만 측정해요 (v0.3 확정).** 전송이 실패하거나 브라우저가 `offline`이 되면 프론트가 바로 일시정지(`PAUSE`, reason `OFFLINE`)하고 "연결이 끊겨 일시정지했어요"를 띄워요. 연결이 돌아오면 사용자가 재개해요.
4. 서버는 묶음을 받을 때마다 `last_seen_at`을 갱신해요. **2분 넘게 아무것도 오지 않은 뒤** 도착한 묶음이면 그 공백을 순공으로 인정하지 않아요(공백이 시작된 시각에 `SYSTEM` `PAUSE`, reason `CONNECTION_GAP`을 끼워 넣어요).
5. 1시간이 지나도 연락이 없으면 일시정지 상한과 같은 규칙으로 끝내요: `ended_at = last_seen_at`, `end_reason = CONNECTION_LOST`.
6. **화면이 숨겨지면 일시정지해요 (v0.3 확정).** PC에서 다른 탭으로 가거나, 휴대폰에서 다른 앱으로 가거나 화면이 꺼지면 프론트가 바로 `PAUSE`(reason `HIDDEN`)를 보내요. 돌아와서 재개해요.

**집중률(`focus_rate`)을 생성 컬럼으로 두는 이유**

- 쿼리마다 `focus_seconds ÷ (…)`로 계산하면 수련록·통계·보상 판정마다 같은 식을 반복해요. 한 곳이라도 식이 다르면 같은 세션의 집중률이 화면마다 달라져요.
- 서버 코드가 계산해 일반 컬럼에 저장하면, 재계산으로 `focus_seconds`가 바뀔 때 집중률을 같이 고치는 걸 빠뜨릴 수 있어요.
- MySQL 생성 컬럼은 행을 저장할 때마다 **DB가 같은 식으로 다시 계산**해요. 값이 컬럼에 저장돼서 정렬·필터·인덱스에 그대로 쓸 수 있고, 다른 결과 컬럼과 어긋날 수 없어요.

```sql
focus_rate SMALLINT GENERATED ALWAYS AS (
  CASE WHEN focus_seconds + away_seconds + unknown_seconds > 0
       THEN (focus_seconds * 100) DIV (focus_seconds + away_seconds + unknown_seconds)
  END
) STORED
```

- 정수 나눗셈이라 내림이에요. 이탈이 1초라도 있으면 100%가 되지 않아요.
- 일시정지(`paused_seconds`)는 사용자가 스스로 쉰 시간이라 분모에서 빼요. 판정 불가(`unknown_seconds`)는 집중으로 확인되지 않은 시간이라 분모에 넣어요 (v0.4 확정).
- 화면의 **달성률**(실제 순공 ÷ 목표 시간, 폐관 수련만)과는 다른 값이에요. 달성률은 `focus_seconds ÷ target_seconds`로 바로 나오고, 100%를 넘을 수 있어요.

#### `session_events` — 수련 일지 (원본, 추가만)

| 컬럼 | 타입 | 제약 | 설명 | 비고 |
|---|---|---|---|---|
| id | CHAR(36) | PK | 서버가 만들어요 | DB 안에서 이벤트 한 건을 가리키는 키예요 |
| session_id | CHAR(36) | FK → focus_sessions, NOT NULL |  | 어느 세션의 수련 일지인지 정해요 |
| event_id | CHAR(36) | NOT NULL | 프론트가 `crypto.randomUUID()`로 만들어요. START·END·끼워 넣은 PAUSE 등 서버 이벤트는 서버가 만들어요 | 같은 이벤트를 다시 보내도 한 번만 저장되게 하는 멱등 키예요 |
| seq | INT | NOT NULL | 세션 안에서 서버가 붙이는 순번. **같은 시각 이벤트의 순서를 정해요** (예: 화면 숨김 `PAUSE`와 출관 `END`가 같은 ms) | 순공 계산과 수련 일지 표시 순서를 확정해요 |
| type | VARCHAR(20) | NOT NULL | 아래 표 | 순공 계산기가 상태 구간을 나누는 기준이고, 수련 일지에 표시돼요 |
| source | VARCHAR(10) | NOT NULL | `USER`(버튼) / `AI`(카메라 판정) / `SYSTEM`(서버 자동) / `RECOVERY`(새로고침 복구) | 사용자 조작·AI 판정·서버 자동을 구분해 오탐 분석과 문의 대응에 써요 |
| reason | VARCHAR(20) | NULL | `UNKNOWN`일 때 필수: `LOW_LIGHT` / `OCCLUDED` / `CAMERA_LOST` / `OTHER`. `PAUSE`일 때 선택: `OFFLINE` / `CONNECTION_GAP` / `HIDDEN` | 판정 불가·자동 일시정지의 원인을 남겨 안내 문구와 개선에 써요 |
| occurred_at | DATETIME(6) | NOT NULL | 상태가 바뀐 시각 (**프론트 시계**, 계산 기준) | 순공 계산에 쓰는 실제 상태 변화 시각이에요 |
| payload | JSON | NULL | AI 진단값만: 신뢰도, 밝기, 검출기 버전 등. **이미지·영상 금지** | 카메라 판정 품질(오탐·누락)을 검출기 버전별로 분석하는 데 써요 |
| created_at | DATETIME(6) | NOT NULL | **서버가 받은 시각.** `occurred_at`과 차이가 크면 시계 오류나 네트워크 지연을 의심할 수 있어요 | 서버가 받은 시각으로, 지연 전송·시계 오류를 찾아내요 |

- `UNIQUE (session_id, event_id)` — 같은 세션에 같은 이벤트가 두 번 저장되지 않아요. 이미 있으면 저장하지 않고 200 (02 명세).
- `UNIQUE (session_id, seq)` · 인덱스 `(session_id, occurred_at, seq)`
- `CHECK (type <> 'UNKNOWN' OR reason IS NOT NULL)`
- **UPDATE·DELETE를 하지 않아요.** 잘못 들어온 이벤트도 지우지 않고, 계산기가 무시하도록 규칙을 고쳐요. 그래야 "그때 무슨 일이 있었는지"를 다시 볼 수 있어요. 보관 기간은 두지 않아요 (v0.3 확정).
- `payload`에 AI 검출기 버전을 남기면, 모델을 바꾼 뒤 오탐·누락이 늘었는지 버전별로 비교할 수 있어요 (기획서 7장 "오탐과 누락 횟수를 기록").

| type | 바뀌는 상태 | 순공에 합산 | 비고 |
|---|---|---|---|
| `START` | FOCUS | O | 02 명세 |
| `FOCUS` | FOCUS | O | 재개, AI 재실 |
| `AWAY` | AWAY | X | AI만 |
| `UNKNOWN` | UNKNOWN | X | AI, reason 필수 (`CAMERA_LOST` = 카메라 끊김) |
| `PAUSE` | PAUSED | X | 일시정지, 연무장으로 돌아가기, 새로고침 복구(`source=RECOVERY`), 연결 끊김(`OFFLINE`·`CONNECTION_GAP`), 화면 숨김(`HIDDEN`) |
| `GOAL_REACHED` | 그대로 | — | 폐관 수련이 목표에 닿은 시각. **안내만 하고 멈추지 않아요** (v0.3) |
| `END` | — | — | 02 명세 |

#### `focus_segments` — 계산된 구간 (언제든 다시 만들 수 있음)

| 컬럼 | 타입 | 제약 | 설명 | 비고 |
|---|---|---|---|---|
| id | CHAR(36) | PK |  | 구간 한 건을 가리키는 키예요 |
| session_id | CHAR(36) | FK → focus_sessions, NOT NULL |  | 어느 세션의 구간인지 정해요. 다시 계산할 때 이 값으로 지우고 새로 만들어요 |
| seq | INT | NOT NULL | 구간 순서 | 수련 구간 띠를 그리는 순서예요 |
| state | VARCHAR(10) | NOT NULL | `FOCUS` / `AWAY` / `UNKNOWN` / `PAUSED` | 구간 띠의 색과, 순공(FOCUS만)·이탈·일시정지 합계를 나누는 기준이에요 |
| reason | VARCHAR(20) | NULL | UNKNOWN·PAUSE 구간의 사유 | 판정 불가·자동 일시정지 구간에 원인을 표시해요 |
| started_at / ended_at | DATETIME(6) | NOT NULL | **초 단위로 내림해서** 저장 | 자정을 넘는 세션을 날짜별로 나눠 일간 통계에 넣는 경계예요 |
| seconds | INT | NOT NULL | `ended_at - started_at` (정수 초) | 세션 결과 컬럼(`focus_seconds` 등)을 합산하는 재료예요 |

- `UNIQUE (session_id, seq)` · `CHECK (ended_at >= started_at)`
- **시각을 초 단위로 맞추는 이유:** 경계가 모두 정수 초면 "세션 순공 = 날짜별로 나눈 순공의 합"이 1초도 어긋나지 않아요. 기획서 M02 완료 기준이 "세션 상세 합계 = 통계 합계"예요.
- **왜 필요한가:** 자정을 넘는 세션을 한국 시간 자정 경계로 나눠 일간 통계에 넣으려면 합계가 아니라 **구간의 시작·끝**이 있어야 해요. 수련 상세의 "수련 구간 띠"(M02 구간별 상세)도 이 표를 그대로 그려요.
- **원본이 아니에요.** 출관할 때 `session_events`로 만들고, 재계산할 때 세션 단위로 지우고 다시 넣어요. 그래서 FK는 `ON DELETE CASCADE`예요.
- `GOAL_REACHED`는 구간을 나누지 않아요 (02 명세 4장과 같아요).

---

### 4-5. 성장 (내공 · 경지 · 퀘스트 · 화산파 랭킹 · 절기)

```mermaid
erDiagram
    users ||--|| user_growth : "잔액"
    focus_sessions ||--o| session_rewards : "출관 보상 판정"
    session_rewards ||--o{ inner_power_ledger : "지급·조정"
    users ||--o{ inner_power_ledger : "내공 원장"
    users ||--o{ quest_claims : "퀘스트 보상"
    quest_claims ||--o| inner_power_ledger : "퀘스트 지급"
    users ||--o{ ranking_snapshots : "매시 순위"
    user_growth {
        char(36) user_id PK, FK
        bigint inner_power "원장 합계 캐시"
        varchar realm_code "현재 경지 캐시"
        int version
        datetime(6) updated_at
    }
    session_rewards {
        char(36) id PK
        char(36) session_id FK, UK "세션당 1건"
        char(36) user_id FK
        varchar status "GRANTED, NOT_ELIGIBLE"
        int amount "최종 지급량"
        int base_minutes "순공 분"
        numeric multiplier "최종 배율"
        boolean goal_reached "폐관 목표 달성 1.2배"
        boolean penalized "폐관 집중률 0.5배"
        varchar event_code "절기 (v0.7)"
        numeric event_multiplier "절기 1.5배 (v0.7)"
        varchar reason_code "미지급 사유"
        varchar promoted_to_realm "경지 상승 (V4)"
        varchar rule_version "보상 규칙 버전"
        json calc_input "계산에 쓴 값"
        int version
        datetime(6) created_at
        datetime(6) updated_at
    }
    inner_power_ledger {
        char(36) id PK
        char(36) user_id FK
        varchar entry_type "SESSION_REWARD, REWARD_ADJUST, QUEST_REWARD"
        int amount "양수 또는 음수"
        char(36) session_reward_id FK
        char(36) quest_claim_id FK "v0.7"
        varchar memo
        datetime(6) created_at
    }
    quest_claims {
        char(36) id PK
        char(36) user_id FK
        varchar period_type "DAILY, WEEKLY"
        date period_start
        varchar quest_code
        varchar catalog_version
        json progress
        int reward
        datetime(6) claimed_at
    }
    ranking_snapshots {
        char(36) id PK
        datetime(6) captured_at "매시 정각"
        varchar period_type "TOTAL, WEEK"
        char(36) user_id FK
        int ranking
        bigint score
    }
    solar_terms {
        date term_date PK
        varchar term_code "DAESEOL ..."
        varchar source "KASI, CALC"
    }
```

**흐름:** 출관 확정(자동 종료 포함) → `session_rewards`에 판정 1건(지급 / 미지급 + 사유) → 지급이면 같은 트랜잭션에서 `inner_power_ledger`에 `SESSION_REWARD` 추가 → `user_growth.inner_power` 더하고 경지 다시 계산.
퀘스트 [받기]도 같은 모양이에요: `quest_claims` 1건 → 원장 `QUEST_REWARD` → 잔액·경지 (v0.7).

**무인 성장 단계 · 영웅담 (v0.7, 테이블 없음):** 단계(1.3 · 1.6 · 1.9)와 익힌 동작, 영웅담에서 열린 장은 모두 **누적 내공으로 계산**해요. 단계 기준 = 경지 시작 내공 + 경지 구간 × 0.3 / 0.6 / 0.9 (생사경 구간 40,000). 경지(`realm_code`)처럼 따로 저장하지 않아요.

**내공은 쌓이기만 해요 (v0.3 확정).** 쓰는 곳(해금 구매 등)이 없어요. 원장 구조는 나중에 쓰는 곳이 생겨도 그대로 써요.

**화산파 랭킹 (v0.7 개편)** — 사이드탭 [랭킹] 화면에서 **화산파 안 개인 순위**를 보여요. 기준은 **내공**, 기간은 **누적**과 **이번 주**(월요일 0시부터, 한국 날짜)예요. 문파는 화산파 하나만 가정해서 v0.3의 문파끼리 비교와 오늘 · 이번 달 기간은 뺐어요.

- 매시 정각 정기 작업이 누적·이번 주 순위를 계산해 `ranking_snapshots`에 남겨요. 화면은 가장 최근 스냅숏을 읽어서 요청마다 원장을 합산하지 않아요.
- 순위 변동(▲n · ▼n · –)은 직전 스냅숏 순위와 비교해요. 처음 오른 사람은 NEW예요.
- 내공은 출관할 때 생기므로, 자정을 넘긴 수련의 내공은 **끝난 날**에 들어가요. 재판정 차액(`REWARD_ADJUST`)과 퀘스트 보상(`QUEST_REWARD`)은 그 항목이 생긴 날에 들어가요.
- 누적은 `user_growth.inner_power`를 그대로 써요.
- 개발용 admin 계정과 탈퇴 신청 중인 계정은 빼요. 같은 내공이면 공동 순위(`RANK()`)예요.
- 화면: 상위 3인 단상 · 4~10위 · 내 순위 앞뒤 2명, 맨 위에 내 순위 카드(순위 · 상위 n% · 경지 · 변동).
- 하루 상한 같은 조작 방지는 두지 않아요 (v0.3 확정). 집중 판정을 브라우저가 해서 개발자 도구로 조작할 수 있다는 점은 알고 가요. 의심되면 `session_events`의 `source`·`payload`로 확인해요.

```sql
-- 매시 정각 스냅숏: 이번 주 [:weekFrom, :now) 화산파 개인 순위 (내공 기준)
INSERT INTO ranking_snapshots (id, captured_at, period_type, period_start, sect_code, user_id, ranking, score)
SELECT UUID(), :capturedAt, 'WEEK', :weekStart, u.sect_code, u.id,
       RANK() OVER (ORDER BY SUM(l.amount) DESC), SUM(l.amount)
FROM inner_power_ledger l
JOIN users u ON u.id = l.user_id
WHERE u.sect_code = :sect AND u.role = 'USER' AND u.status = 'ACTIVE'
  AND l.created_at >= :weekFrom AND l.created_at < :capturedAt
GROUP BY u.id, u.sect_code;

-- 누적: 잔액 캐시 기준
SELECT u.id, g.inner_power, RANK() OVER (ORDER BY g.inner_power DESC) AS ranking
FROM user_growth g
JOIN users u ON u.id = g.user_id
WHERE u.sect_code = :sect AND u.role = 'USER' AND u.status = 'ACTIVE' AND g.inner_power > 0;
```

(실제 구현의 UUID는 앱에서 만든 UUIDv7을 넣어요. 위 `UUID()`는 설명용이에요.)

#### `user_growth` — 내공 잔액 · 경지 (1:1)

| 컬럼 | 타입 | 제약 | 설명 | 비고 |
|---|---|---|---|---|
| user_id | CHAR(36) | PK, FK → users | 가입할 때 같이 만들어요 | PK라서 사용자당 성장 정보가 하나뿐이도록 보장해요 |
| inner_power | BIGINT | NOT NULL, 기본 0, CHECK ≥ 0 | **원장 합계의 캐시.** 원장과 다르면 원장이 맞아요 (10장 점검 쿼리 1) | 상태판의 내공과 다음 경지까지 남은 양을 원장 합산 없이 빠르게 보여 줘요 |
| realm_code | VARCHAR(20) | NOT NULL, 기본 `SAMRYU` | 현재 경지 캐시. 경지 상승 연출("이류에 올랐어요")을 위해 이전 값과 비교해요. 재판정으로 내공이 줄어도 **내리지 않아요** (v0.4 확정) | 경지 이름 표시와 "경지 상승" 연출 판단에 써요 |
| version | INT | NOT NULL | 출관 두 건이 동시에 끝나도 잔액이 꼬이지 않게 | 출관 두 건이 동시에 내공을 더해도 값이 꼬이지 않게 해요 |
| updated_at | DATETIME(6) | NOT NULL |  | 내공이 마지막으로 바뀐 시각이에요. 잔액 문의 때 확인해요 |

- **연속 수련일 (v0.6 확정)** = 그날 하루 목표(`user_daily_goals`, 최소 60분)를 채운 날이 이어진 수예요. 오늘 아직 못 채웠으면 어제까지로 세요.
- 총 순공, 수련 횟수, 연속 수련일, 입문 n일째, 오늘 내공은 **저장하지 않고 계산**해요 (세션·원장에서 바로 나와요). 느려지면 그때 캐시를 추가해요.

#### `session_rewards` — 출관 보상 판정 (세션당 1건)

| 컬럼 | 타입 | 제약 | 설명 | 비고 |
|---|---|---|---|---|
| id | CHAR(36) | PK | 패키지 설계의 `InnerPowerGrant` | 원장 항목이 "어느 판정에서 생긴 내공인지" 가리키는 키예요 |
| session_id | CHAR(36) | FK → focus_sessions, NOT NULL, **UNIQUE** | **중복 지급 방지의 핵심** (M12 완료 기준) | 세션당 판정이 한 건만 생기게 해서 중복 지급을 막아요 |
| user_id | CHAR(36) | FK → users, NOT NULL | 내역 조회용 | 무인 성장 화면의 "내공 획득 내역"을 사용자별로 조회해요 |
| status | VARCHAR(14) | NOT NULL | `GRANTED` / `NOT_ELIGIBLE` | 내역에 지급·미지급을 구분해 보여 줘요 |
| amount | INT | NOT NULL, CHECK ≥ 0 | 최종 지급량 = `floor(base_minutes × multiplier)`. 0이면 `GRANTED`가 아니라 `NOT_ELIGIBLE` | 출관 결과와 내역에 보이는 최종 지급량이에요. 원장 합계와 대조하는 기준이에요 |
| base_minutes | INT | NOT NULL | 기준 시간 = 순공 분(내림). 목표를 넘긴 시간도 포함 | 계산식 설명("순공 50분 × 1.2")의 앞부분이에요 |
| multiplier | DECIMAL(3,2) | NOT NULL | 최종 배율: `1.00` / `1.20`(폐관 목표 달성) / `0.50`(폐관 집중률 70% 미만). 절기 날은 × 1.5 (`1.50` · `1.80` · `0.75`, v0.7) | 계산식 설명의 배율 부분이에요 |
| goal_reached | BOOLEAN | NOT NULL, 기본 false | 폐관 수련에서 순공이 목표에 닿았는지 | "목표 달성 1.2배" 표시에 써요 |
| penalized | BOOLEAN | NOT NULL, 기본 false | 폐관 수련 집중률 70% 미만 0.5배 적용 여부 | "집중률 70% 미만 0.5배" 표시와 적용 통계에 써요 |
| event_code | VARCHAR(20) | NULL | 수련이 끝난 날이 24절기면 절기 코드 (`DAESEOL` …, 5장 `SolarTerm`) (v0.7) | 출관 결과·내역의 "대설 수련 1.5배" 사유예요 |
| event_multiplier | DECIMAL(3,2) | NOT NULL, 기본 1.00 | 절기면 `1.50`, 아니면 `1.00`. **`multiplier`에 이미 곱한 값**이에요 (v0.7) | 배율 사유를 나눠 보여 줘요. `CHECK`로 절기 코드와 짝을 맞춰요 |
| reason_code | VARCHAR(30) | NULL | 미지급 사유: `BELOW_MIN_FOCUS`(순공 1분 미만), `BELOW_MIN_REWARD`(배율을 곱한 지급량이 0, V4), `SESSION_DISCARDED` | 내역의 미지급 사유 문구를 정해요 |
| promoted_to_realm | VARCHAR(20) | NULL | 이 지급으로 오른 경지 (V4). 지급(`GRANTED`)일 때만, 삼류 제외 | 출관 결과의 경지 상승 연출을 다시 보여 줄 때 써요 |
| rule_version | VARCHAR(20) | NOT NULL | 어떤 보상 규칙으로 계산했는지 (예: `v1`) | 보상 규칙이 바뀌거나 버그가 있을 때 어느 규칙으로 계산했는지 골라 재판정해요 |
| calc_input | JSON | NOT NULL | 계산에 쓴 값: `{"kind":"SECLUSION","focusSeconds":3120,"targetSeconds":3000,"focusRate":82,"endReason":"USER"}` | "왜 이만큼 받았어요?" 문의에 계산 근거를 그대로 보여 줘요 |
| version | INT | NOT NULL |  | 재판정이 동시에 일어나도 판정이 꼬이지 않게 해요 |
| created_at / updated_at | DATETIME(6) | NOT NULL |  | 처음 판정한 시각과 마지막 재판정 시각이에요 |

- 보상 규칙 `v1` (v0.3 확정):
  - 기준 = 순공 분(내림). 목표를 넘긴 시간도 포함해요. 순공 1분 미만이면 0이라 `NOT_ELIGIBLE`이에요.
  - **운기 조식:** × 1.0. 집중률과 상관없어요.
  - **폐관 수련:** × 1.0. **목표를 채우면 × 1.2**, **집중률 70% 미만이면 × 0.5**예요. **둘 다 해당하면 0.5배만** 줘요. 1.2배는 없어요 (v0.4 확정, 지금 프론트와 같음).
  - **자동 종료된 수련**(`PAUSE_TIMEOUT`, `CONNECTION_LOST`)은 자동 종료된 시각까지의 순공으로 똑같이 계산해요.
  - 예: 폐관 목표 50분·순공 52분·집중률 82% → 52 × 1.2 = **62** / 폐관 목표 50분·순공 40분·집중률 82% → **40** / 폐관 순공 40분·집중률 65% → 40 × 0.5 = **20** / 운기 순공 40분·집중률 60% → **40**
- **보상 규칙 `v2` (v0.7):** `v1`에 절기 보너스를 더했어요. 수련이 끝난 날(한국 날짜)이 `solar_terms`에 있으면 최종 배율 × 1.5예요. 예: 폐관 목표 50분·순공 52분·82%·대설 → 52 × 1.8 = **93**.
- 무인 성장 화면의 **"내공 획득 내역"**(출관별 지급량과 미지급 사유)이 이 테이블이에요.
- 원장과 분리한 이유: **판정**(이 세션은 얼마를 받아야 하나)과 **돈의 이동**(실제로 잔액이 얼마 바뀌었나)은 다른 질문이에요. 규칙 버그로 재판정하면 이 행을 고치고, 차액은 원장에 `REWARD_ADJUST`로 남아요.

#### `inner_power_ledger` — 내공 원장 (추가만)

| 컬럼 | 타입 | 제약 | 설명 | 비고 |
|---|---|---|---|---|
| id | CHAR(36) | PK |  | 원장 항목 하나를 가리키는 키예요 |
| user_id | CHAR(36) | FK → users, NOT NULL |  | 사용자별 원장 합계(= 정확한 내공)를 구하는 기준이에요 |
| entry_type | VARCHAR(20) | NOT NULL | `SESSION_REWARD`(출관 지급) / `REWARD_ADJUST`(보상 규칙 버그를 고친 뒤 재판정 차액, ±) / `QUEST_REWARD`(퀘스트 보상, v0.7) | 지급과 재판정·퀘스트를 구분해 내역 표시와 점검에 써요 |
| amount | INT | NOT NULL, CHECK ≠ 0 |  | 잔액 변화량이에요. 모두 더하면 그 사용자의 정확한 내공이에요 |
| session_reward_id | CHAR(36) | FK → session_rewards, NULL | `SESSION_REWARD`·`REWARD_ADJUST`면 필수 (v0.7부터 NULL 허용) | 어느 출관 보상에서 생긴 항목인지 연결해 이중 지급을 막아요 |
| quest_claim_id | CHAR(36) | FK → quest_claims, NULL, UNIQUE | `QUEST_REWARD`면 필수 (v0.7) | 퀘스트 받기 1건에 원장 1줄만 생기게 해요 |
| initial_session_reward_id | CHAR(36) | 생성 컬럼, UNIQUE | `SESSION_REWARD`이면 보상 판정 UUID, 나머지는 NULL | 최초 수련 보상 원장 행의 중복을 막아요 |
| memo | VARCHAR(200) | NULL | 재판정이면 사유 필수 | 왜 다시 판정했는지 남겨요 |
| created_at | DATETIME(6) | NOT NULL |  | 원장 순서와 "오늘 내공 +N" 계산에 써요 |

- `entry_type = 'SESSION_REWARD'`일 때만 `session_reward_id`를 담는 생성 컬럼 `initial_session_reward_id`에 UNIQUE — 판정 테이블에 이어 **이중 지급 2차 방어선**이에요.
- `CHECK (entry_type <> 'REWARD_ADJUST' OR memo IS NOT NULL)`
- `CHECK`: 출관 항목은 `session_reward_id`만, 퀘스트 항목은 `quest_claim_id`만 있어요. 퀘스트 항목은 양수예요 (v0.7).
- 인덱스: `(user_id, created_at DESC)` — 내 내역 · `(created_at)` — 오늘·이번 달 랭킹
- **UPDATE·DELETE를 하지 않아요.** 틀린 지급은 음수 항목으로 바로잡아요. 그래서 "왜 내공이 이만큼이에요?" 문의에 항목 하나하나로 답할 수 있어요.
- v0.2의 관리자 보정(`ADMIN_ADJUST`, `created_by`)은 뺐어요 (v0.3 확정: 운영자 관리 기능 없음). 개발 중 데이터를 고쳐야 하면 재판정(`REWARD_ADJUST`)으로 남겨요.

#### `quest_claims` — 퀘스트 보상 받기 (v0.7 신규)

- `GET /api/quests`는 요청 시각 기준으로 일일·주간 후보와 진행도, 기존 수령 여부를 함께 읽는다. V20에서 회차 메모를 추가하고 V21에서 수련 종료일과 방 입장일 범위 조회 인덱스를 추가했다.
- `POST /api/quests/{code}/claim`은 `periodType`, `periodStart`, `catalogVersion`을 받는다. 기존 수령이면 최초 지급액과 시각을 반환한다. 새 요청은 기간·버전 변경 시 409 `QUEST_EXPIRED`, 미선정 시 404 `QUEST_NOT_SELECTED`, 미달 시 409 `QUEST_NOT_COMPLETED`로 거부한다.
- `GET /api/growth`는 본인의 누적 내공, 경지, 버전, 한국 날짜와 당일 원장 합계를 반환한다.


| 컬럼 | 타입 | 제약 | 설명 | 비고 |
|---|---|---|---|---|
| id | CHAR(36) | PK |  | 원장 `QUEST_REWARD` 항목이 가리키는 키예요 |
| user_id | CHAR(36) | FK → users, NOT NULL |  | 내 퀘스트만 받게 하는 기준이에요 |
| period_type | VARCHAR(10) | NOT NULL | `DAILY` / `WEEKLY` | 일일·주간 탭이에요 |
| period_start | DATE | NOT NULL | 한국 날짜. 주간은 그 주 월요일 (`CHECK WEEKDAY = 0`) | 기간이 지나면 받지 않은 보상은 사라져요 |
| quest_code | VARCHAR(30) | NOT NULL | 퀘스트 목록의 id (`d-retreat`, `w-focus-600` …) | 어느 퀘스트의 보상인지 정해요 |
| catalog_version | VARCHAR(30) | NOT NULL | 받을 때의 퀘스트 목록 버전 | 목록이 바뀌어도 보상 근거를 남겨요 |
| reward | INT | NOT NULL, CHECK > 0 | 지급한 내공 | 원장 금액과 같아야 해요 (10장 점검 8) |
| progress | JSON | NOT NULL | 받을 때 서버가 계산한 진행도 `{"metric":"todaySessions","current":1,"goal":1}` | "왜 받았어요?" 문의에 근거를 보여 줘요 |
| claimed_at | DATETIME(6) | NOT NULL |  | 받은 시각이에요. 오늘 얻은 내공·이번 주 랭킹은 원장 시각으로 셈해요 |

- `UNIQUE (user_id, period_type, period_start, quest_code)` — **퀘스트마다 기간 안에 한 번만** 받아요. [받기]를 두 번 눌러도 두 번째는 저장된 결과를 돌려줘요.
- 오늘의 퀘스트 4개 · 이번 주 15개는 **사용자 id와 기간을 씨앗으로 정해진 순서**로 뽑아서 저장하지 않아요. 서버는 받기 요청 때 같은 방식으로 뽑아 "오늘 뽑힌 퀘스트인지"와 진행도를 다시 확인해요 (409 `QUEST_NOT_COMPLETED`).
- 진행도는 종료 회차별 순공 1,800초 이상인 수련, 메모, 하루 목표 이력, 방 입장 기록으로 계산해요. 수련은 한국 종료일, 아침(09시 전)과 밤(21시부터)은 입관 시각, 방 입장은 실제 입장일을 써요. 방 입장은 최소 순공과 무관해요. 계획과 타임랩스는 제외해요.
- 가입 첫 주에는 가입일부터 일요일까지 남은 일수로 달성할 수 없는 일수 과제를 제외해요. 다른 목표는 같은 지표여도 각각 받을 수 있어요. 수령 전에는 최신 기록으로 다시 판정하고 수령 후에는 지급 근거와 내공을 유지해요. 절기 배율은 적용하지 않아요.

#### `ranking_snapshots` — 화산파 랭킹 매시 스냅숏 (v0.7 신규)

| 컬럼 | 타입 | 제약 | 설명 | 비고 |
|---|---|---|---|---|
| id | CHAR(36) | PK |  |  |
| captured_at | DATETIME(6) | NOT NULL | 집계 시각 (매시 정각, UTC) | 화면의 "13:00 기준" 표시예요 |
| period_type | VARCHAR(10) | NOT NULL | `TOTAL`(누적) / `WEEK`(이번 주) | 랭킹 탭이에요 |
| period_start | DATE | `WEEK`면 필수 | 그 주 월요일 (한국 날짜) | 주가 바뀐 첫 스냅숏을 알아봐요 |
| sect_code | VARCHAR(20) | NOT NULL | 지금은 `HWASAN` | 문파가 늘면 문파별로 나눠 집계해요 |
| user_id | CHAR(36) | FK → users, NOT NULL |  | 내 순위 카드와 목록의 내 줄이에요 |
| ranking | INT | NOT NULL, CHECK ≥ 1 | `RANK()` (같은 점수 같은 순위) | 순위와 상위 n% 계산 |
| score | BIGINT | NOT NULL, CHECK ≥ 0 | 누적 내공 또는 이번 주 내공 | 내공 막대 |
| week_focus_seconds | INT | NOT NULL, 기본 0 | 이번 주 순공 (끝난 세션 기준) | 목록의 "이번 주 순공" 칸이에요 |

- `UNIQUE (captured_at, period_type, user_id)` · 인덱스 `(sect_code, period_type, captured_at, ranking)` — 한 시각의 순위표, `(user_id, period_type, captured_at)` — 내 직전 순위
- **7일 보관해요.** 매일 새벽 정리 작업이 7일 지난 스냅숏을 지워요. 계산 결과라 언제든 원장에서 다시 만들 수 있어요.
- 탈퇴 신청 계정은 다음 집계부터 빠지고, 30일 뒤 계정 정리 때 스냅숏도 같이 지워요.

#### `solar_terms` — 24절기 날짜 (v0.7 신규)

| 컬럼 | 타입 | 제약 | 설명 | 비고 |
|---|---|---|---|---|
| term_date | DATE | PK | 절기 날 (한국 날짜) | "오늘이 절기인가"를 PK 하나로 찾아요 |
| term_code | VARCHAR(20) | NOT NULL, CHECK 24개 | 5장 `SolarTerm` (`IPCHUN` … `DAEHAN`) | 보상 판정의 `event_code`예요 |
| term_name | VARCHAR(4) | NOT NULL | 대설 | 수련 현황판의 (대설) 표시예요 |
| source | VARCHAR(10) | NOT NULL | `KASI`(한국천문연구원 특일 정보) / `CALC`(태양 황경 계산값) | 공공데이터를 못 받았을 때 계산값으로 채웠는지 알아봐요 |
| fetched_at | DATETIME(6) | NOT NULL |  | 받은 시각이에요 |

- 매년 12월 1일 새벽에 다음 해 절기 24개를 받아요. 실패하면 매일 다시 시도하고, 그동안은 계산값(`CALC`, 오차 약 15분)으로 채워 둬요. 받으면 `KASI` 값으로 덮어써요.
- 사용자 데이터가 아니라 탈퇴 정리 대상이 아니에요.

---

### 4-6. 문파 (합동 수련방)

```mermaid
erDiagram
    users ||--o{ study_rooms : "방장"
    study_rooms ||--o{ room_members : "멤버"
    users ||--o{ room_members : "방 닉네임"
    study_rooms ||--o{ room_participations : "입장 기록"
    room_members ||--o{ room_participations : "입장 기록"
    study_rooms ||--o{ room_notices : "공지"
    room_members ||--o{ room_notices : "작성"
    room_notices ||--o{ room_notice_replies : "답변"
    room_members ||--o{ room_notice_replies : "답변 작성"
    study_rooms ||--o{ room_activity_logs : "방 활동"
    study_rooms {
        char(36) id PK
        char(36) host_id FK "지금 방장"
        varchar name
        varchar category "CERTIFICATE ..."
        smallint goal_minutes "하루 목표"
        smallint capacity "2~30"
        varchar password_hash "NULL이면 누구나"
        varchar description
        varchar nickname_rule
        varchar status "OPEN, CLOSED"
        int version
    }
    room_members {
        char(36) id PK
        char(36) room_id FK
        char(36) user_id FK
        varchar nickname "방 안 UNIQUE"
        varchar status_message
        varchar display_mode "CAMERA, PET"
        varchar pet_look "WHITE, GOLD, INK"
        datetime(6) last_entered_at
        datetime(6) left_at "그만둔 시각"
    }
    room_participations {
        char(36) id PK
        char(36) room_id FK
        char(36) user_id FK
        char(36) member_id FK
        datetime(6) video_consented_at
        datetime(6) joined_at
        datetime(6) left_at "NULL이면 방 안"
        varchar leave_reason
    }
    room_notices {
        char(36) id PK
        char(36) room_id FK
        char(36) author_member_id FK
        varchar body
        boolean pinned
        datetime(6) deleted_at
    }
    room_notice_replies {
        char(36) id PK
        char(36) notice_id FK
        char(36) member_id FK
        varchar body
        datetime(6) deleted_at
    }
    room_activity_logs {
        char(36) id PK
        char(36) room_id FK
        char(36) user_id FK
        varchar type "MEMBER_JOINED, JOINED ..."
        json payload
        datetime(6) created_at
    }
```

**계속 유지되는 방이에요 (v0.7 개편).** v0.3의 "그때그때 여는 방(마지막 사람이 나가면 닫힘)"을 스터디 그룹처럼 바꿨어요. 방을 만들면 **공개 목록**에 카테고리별로 보이고, 들어온 사람은 **멤버**(`room_members`)로 남아요. [문파로 나가기]는 접속만 끝내고(`room_participations.left_at`), [방 그만두기]를 해야 멤버에서 빠져요(`room_members.left_at`). 마지막 멤버가 그만두면 방이 닫혀요.

| 동작 | 바뀌는 행 |
|---|---|
| 방 만들기 | `study_rooms` + 방장 `room_members` + (첫 공지가 있으면) 고정 `room_notices` + `ROOM_CREATED` 로그 |
| 처음 입장 (입장 준비) | 비밀번호 확인 → `room_members` 추가(`MEMBER_JOINED`) → `room_participations` 추가(`JOINED`) |
| 다시 입장 | `room_members.last_entered_at` 갱신 → `room_participations` 새 행 |
| 내 자리 설정 | `room_members`의 닉네임·상태 메시지·모습 수정 (`version` 비교) |
| 문파로 나가기 · 연결 끊김 2분 | `room_participations.left_at` (`LEFT` / `DISCONNECTED`), 멤버 자리는 오프라인으로 남음 |
| 방 그만두기 | `room_members.left_at` (`QUIT`) + 접속 중이면 `room_participations.left_at` (`QUIT`) |

#### `study_rooms` — 합동 수련방 (M08)

| 컬럼 | 타입 | 제약 | 설명 | 비고 |
|---|---|---|---|---|
| id | CHAR(36) | PK |  | 멤버·참여 기록·공지·활동 로그가 가리키는 키예요 |
| host_id | CHAR(36) | FK → users, NOT NULL | 지금 방장. 처음에는 만든 사람 | 방 설정 변경·공지 작성 같은 방장 권한을 확인해요 |
| name | VARCHAR(40) | NOT NULL | 방장이 나중에 바꿀 수 있어요 (v0.6) | 방 목록 카드와 수련방 제목이에요 |
| category | VARCHAR(20) | NOT NULL, CHECK 6개 | 5장 `RoomCategory` — 자격증·어학·공무원·NCS·취업·코딩·자기계발 (v0.7) | 방 목록 카테고리 칩으로 걸러요 |
| goal_minutes | SMALLINT | NOT NULL, 기본 240, CHECK 60~960 · 60의 배수 | 하루 목표 순공 (1~16시간) (v0.7) | 방 목록의 "하루 목표"와 자리의 "목표 달성" 판정이에요 |
| capacity | SMALLINT | NOT NULL, 기본 12, CHECK 2~30 | 최대 인원 = **멤버 수** 한도. 방장이 2~30명 중 골라요 (v0.7, v0.3의 2~6명에서 바뀜). 나중에 바꿀 때는 지금 멤버 수보다 적게 할 수 없어요 | 정원만큼 자리를 그리고, 멤버가 될 때 정원을 넘지 않게 검사해요 |
| password_hash | VARCHAR(100) | NULL | 비밀번호 방이면 숫자 4~8자리의 BCrypt 해시, NULL이면 누구나 입장 (v0.7) | 처음 입장할 때만 확인해요. 방장·이미 멤버인 사람은 묻지 않아요 |
| description | VARCHAR(200) | NULL | 방 소개 (v0.7) | 방 목록 카드 두 줄과 방 소개 화면이에요 |
| nickname_rule | VARCHAR(60) | NULL | 방장이 정한 닉네임 규칙 (예: "닉네임 뒤에 목표 과목을 붙여 주세요") (v0.7) | 입장 준비의 닉네임 규칙 맨 위에 강조해요 |
| status | VARCHAR(10) | NOT NULL, 기본 `OPEN` | `OPEN` / `CLOSED` | 닫힌 방은 목록에서 빼고 입장을 막아요 |
| closed_at | DATETIME(6) | NULL | 마지막 멤버가 그만둔 시각 | 방이 언제 닫혔는지 확인해요 |
| version | INT | NOT NULL |  | 방장 변경·설정 변경·닫기가 동시에 일어날 때 덮어쓰기를 막아요 |
| created_at / updated_at | DATETIME(6) | NOT NULL |  | 방 개설·수정 시각이에요. 방 목록은 최신순이에요 |

- 인덱스 `(status, category, created_at)` — 문파 방 목록 (열린 방, 카테고리별 최신순)
- **방 설정 변경 (v0.7 확장):** 방장만 이름·카테고리·하루 목표·정원·비밀번호·소개·닉네임 규칙을 바꿔요. 방 행을 잠그고 지금 멤버 수를 센 뒤 정원을 고쳐요. 비밀번호를 바꿔도 이미 멤버인 사람은 그대로 들어와요. `ROOM_UPDATED` 로그를 남겨요.
- **정원 초과 방지:** 멤버가 될 때 `SELECT … FROM study_rooms WHERE id = ? FOR UPDATE`로 방 행을 잠그고 `left_at IS NULL`인 멤버 수를 세요. 두 명이 마지막 자리에 동시에 들어와도 한 명만 멤버가 돼요 (409 `ROOM_FULL`).
- **비밀번호:** 원문은 저장하지 않고 BCrypt 해시만 둬요. 틀리면 403 `ROOM_PASSWORD_MISMATCH`예요. 같은 방에 연속으로 5번 틀리면 1분 동안 막아요(서버 메모리).
- **방장은 넘기고 그만둬요 (v0.3 확정, v0.7에서 "나가기" → "그만두기").** 방장이 그만두려면 남은 멤버 중 한 명에게 방장을 넘겨요(`host_id` 변경, `HOST_CHANGED` 로그). 혼자 남은 방장이 그만두면 방이 닫혀요.
- **방장 미접속 위임 (v0.7):** 방이 계속 유지되므로 v0.5의 "방장 연결이 2분 끊기면 무작위 위임"은 뺐어요. 대신 매일 새벽, 30일 넘게 들어오지 않은(`room_members.last_entered_at`) 방장을 최근 30일 안에 들어온 멤버 중 무작위로 바꿔요(`HOST_CHANGED`, `payload` `{"reason":"INACTIVE"}`). 들어온 멤버가 없으면 그대로 둬요.
- 방 멤버 수, "수련 중 n명", 하루 목표 달성 수는 **저장하지 않고 계산**해요 (멤버, 참여 기록, 각자의 ACTIVE 세션과 오늘 끝난 세션).

#### `room_members` — 방 멤버 (v0.7 신규)

| 컬럼 | 타입 | 제약 | 설명 | 비고 |
|---|---|---|---|---|
| id | CHAR(36) | PK |  | 참여 기록·공지·답변이 가리키는 키예요 |
| room_id | CHAR(36) | FK → study_rooms, NOT NULL |  | 어느 방의 멤버인지 정해요 |
| user_id | CHAR(36) | FK → users, NOT NULL |  | 누구인지 정해요. 같은 방에 한 사람은 멤버 1명이에요 |
| nickname | VARCHAR(12) | NOT NULL, CHECK 2~12자 | **방 안에서만 보이는 닉네임** (기본값은 무호) | 자리·공지·답변에 보이는 이름이에요 |
| nickname_lower | VARCHAR(12) | 생성 컬럼 | `LOWER(nickname)` | 같은 방 닉네임 중복을 대소문자 무시로 막아요 |
| status_message | VARCHAR(30) | NULL | 상태 메시지 ("오늘은 SQL 활용 끝내기") | 자리의 한 줄이에요. 없으면 상태(수련 중·자리 비움·오늘 아직)를 보여 줘요 |
| display_mode | VARCHAR(10) | NOT NULL, 기본 `PET` | `CAMERA`(카메라 영상) / `PET`(영물로 대신) | 자리에 영상을 연결할지 정해요. `CAMERA`는 입장마다 영상 공유 동의가 필요해요 |
| pet_look | VARCHAR(10) | NOT NULL, 기본 `WHITE` | `WHITE`(백호) / `GOLD`(금호) / `INK`(묵호) | 영물 자리의 모습이에요 |
| joined_at | DATETIME(6) | NOT NULL | 멤버가 된 시각 | "방에 들어온 지 n일" 같은 표시와 정렬에 써요 |
| last_entered_at | DATETIME(6) | NOT NULL | 마지막 입장 시각 | 방장 미접속 위임과 "최근 들어온 멤버" 판단이에요 |
| left_at | DATETIME(6) | NULL | 그만둔 시각. NULL이면 멤버 | 멤버 수(정원) 계산은 이 값이 NULL인 행만 세요 |
| leave_reason | VARCHAR(16) | NULL | `QUIT`(그만두기) / `WITHDRAWN`(회원 탈퇴) / `ROOM_CLOSED` | 왜 멤버에서 빠졌는지 남겨요 |
| active_room_id | CHAR(36) | 생성 컬럼 | 멤버인 동안만 `room_id`, 그만두면 NULL | 아래 두 UNIQUE의 기준이에요 |
| version | INT | NOT NULL |  | 두 탭에서 내 자리 설정을 동시에 고칠 때 덮어쓰기를 막아요 |
| updated_at | DATETIME(6) | NOT NULL |  | 마지막으로 자리 설정을 바꾼 시각이에요 |

- `UNIQUE (active_room_id, nickname_lower)` — **같은 방 멤버끼리 닉네임이 겹치지 않아요** (409 `ROOM_NICKNAME_TAKEN`). 그만둔 사람의 닉네임은 풀려요.
- `UNIQUE (active_room_id, user_id)` — 한 사람은 한 방에 멤버 1명이에요. 그만둔 뒤 다시 들어오면 새 행이에요.
- `CHECK ((left_at IS NULL) = (leave_reason IS NULL))` · 인덱스 `(user_id, left_at)` — 내가 멤버인 방
- **여러 방의 멤버**가 될 수 있지만, **동시에 접속해 있는 방은 하나**예요 (`room_participations.present_user_id`).
- 닉네임 규칙의 금지어(욕설·비하·광고·연락처)는 서버의 금지어 목록으로 검사해요. 방장 규칙("목표 과목 붙이기")은 안내만 하고 막지 않아요.

#### `room_participations` — 방 입장 기록 (입장 1회 = 1행, v0.3 신규)

| 컬럼 | 타입 | 제약 | 설명 | 비고 |
|---|---|---|---|---|
| id | CHAR(36) | PK |  | 입장 한 번을 가리키는 키예요 |
| room_id | CHAR(36) | FK → study_rooms, NOT NULL |  | 어느 방에 들어갔는지 정해요. 방 API 권한 검사(지금 이 방 안에 있는가)의 기준이에요 |
| user_id | CHAR(36) | FK → users, NOT NULL |  | 누가 들어갔는지 정해요. "한 번에 한 방" 제약의 기준이에요 |
| member_id | CHAR(36) | FK → room_members, NOT NULL | 어느 멤버 자리로 들어왔는지 (v0.7, v0.6의 `invite_id`를 대신해요) | 자리의 닉네임·모습을 찾고, 퀘스트 "합동 수련방 참여" 진행도에 써요 |
| video_consented_at | DATETIME(6) | NULL | **이번 입장에서** 영상 공유에 동의한 시각. 카메라 모습으로 들어올 때마다 새로 받아요 (v0.3 확정) | 동의 화면을 거쳤다는 증빙이에요. 이 값이 없으면 카메라 자리를 켤 수 없어요 |
| joined_at | DATETIME(6) | NOT NULL | 입장 시각 | 자리 정렬·이번 주 참여 횟수에 써요 |
| left_at | DATETIME(6) | NULL | NULL이면 지금 방 안 | 지금 접속 중인지 판단해요 |
| present_user_id | CHAR(36) | 생성 컬럼, UNIQUE | 방 안에 있는 사용자의 UUID, 나머지는 NULL | 사용자별 접속 중인 방을 하나로 제한해요 |
| leave_reason | VARCHAR(16) | NULL | `LEFT`(문파로 나가기) / `DISCONNECTED`(연결이 끊기고 2분 안에 돌아오지 않음) / `QUIT`(방 그만두기, v0.7) / `ROOM_CLOSED` / `WITHDRAWN`(탈퇴 신청) | 왜 나갔는지 남겨 연결 문제를 분석해요 |

- `left_at IS NULL`일 때만 `user_id`를 담는 생성 컬럼 `present_user_id`에 UNIQUE — **한 번에 한 방**에만 접속해요.
- `CHECK ((left_at IS NULL) = (leave_reason IS NULL))` · 인덱스 `(room_id, left_at)` — 방 안 접속자
- 다시 들어오면 **새 행**이 생기고, 카메라 모습이면 영상 공유 동의도 다시 받아요.
- **내보내기(추방)는 없어요** (v0.3 확정).
- 카메라를 지금 켰는지, 온라인인지 같은 **실시간 상태는 DB에 쓰지 않아요** (서버 메모리). 켜고 끈 기록은 `room_activity_logs`에 남아요.
- 자리 옆의 "오늘 순공"은 각자의 **끝난 세션**에서 계산해요. 방 안에서 시작한 세션인지와 상관없어요.

#### `room_notices` — 방 공지 (v0.7 신규)

| 컬럼 | 타입 | 제약 | 설명 | 비고 |
|---|---|---|---|---|
| id | CHAR(36) | PK |  | 답변이 가리키는 키예요 |
| room_id | CHAR(36) | FK → study_rooms, NOT NULL |  | 어느 방의 공지인지 정해요 |
| author_member_id | CHAR(36) | FK → room_members, NOT NULL | 쓴 사람의 멤버 자리 (방장) | 공지에 방 닉네임을 보여 줘요. 방장이 바뀌어도 쓴 사람은 그대로예요 |
| body | VARCHAR(300) | NOT NULL, CHECK 1~300자 | 공지 본문 | 공지 바 한 줄과 공지 목록이에요 |
| pinned | BOOLEAN | NOT NULL, 기본 false | 고정 공지. 방을 만들 때 쓴 첫 공지는 고정 | 공지 바에 먼저 보이고 목록 맨 위에 와요 |
| version | INT | NOT NULL |  | 고정·해제를 동시에 할 때 덮어쓰기를 막아요 |
| created_at / updated_at | DATETIME(6) | NOT NULL |  | 공지 시각 표시예요 |
| deleted_at | DATETIME(6) | NULL | 숨김 삭제 | 지운 공지와 그 답변을 목록에서 빼요 |

- 공지는 **방장만** 써요. 인덱스 `(room_id, deleted_at, pinned, created_at DESC)` — 고정 먼저, 최신순
- 공지를 올리면 `NOTICE_POSTED` 로그를 남겨요.

#### `room_notice_replies` — 공지 답변 (v0.7 신규)

| 컬럼 | 타입 | 제약 | 설명 | 비고 |
|---|---|---|---|---|
| id | CHAR(36) | PK |  |  |
| notice_id | CHAR(36) | FK → room_notices, NOT NULL |  | 어느 공지의 답변인지 정해요 |
| member_id | CHAR(36) | FK → room_members, NOT NULL | 쓴 멤버 | 답변 앞의 방 닉네임이에요 |
| body | VARCHAR(200) | NOT NULL, CHECK 1~200자 |  | 답변 본문이에요 |
| created_at | DATETIME(6) | NOT NULL |  | 공지 아래 시간순 정렬이에요 |
| deleted_at | DATETIME(6) | NULL | 숨김 삭제. 자기 답변은 본인이, 모든 답변은 방장이 | 지운 답변을 목록에서 빼요 |

- 멤버(그만두지 않은 사람)만 답변해요. 인덱스 `(notice_id, created_at)`

#### `room_activity_logs` — 방 활동 (추가만)

| 컬럼 | 타입 | 제약 | 설명 | 비고 |
|---|---|---|---|---|
| id | CHAR(36) | PK |  | 로그 한 건을 가리키는 키예요 |
| room_id | CHAR(36) | FK → study_rooms, NOT NULL |  | 어느 방의 활동인지 정해요. 방 활동 목록을 이 값으로 조회해요 |
| user_id | CHAR(36) | FK → users, NULL | 시스템 이벤트면 NULL | 누구의 활동인지 표시해요 ("하늘님이 입장했어요") |
| type | VARCHAR(20) | NOT NULL | `ROOM_CREATED` / `MEMBER_JOINED` / `MEMBER_QUIT` / `JOINED` / `LEFT` / `SHARE_ON` / `SHARE_OFF` / `HOST_CHANGED` / `ROOM_UPDATED` / `NOTICE_POSTED` / `DISCONNECTED` / `RECONNECTED` / `ROOM_CLOSED` (v0.7: `INVITE_REISSUED` 삭제, `MEMBER_JOINED`·`MEMBER_QUIT`·`NOTICE_POSTED` 추가) | 방 활동 문구를 정하고, 연결 문제를 분석할 때 종류별로 걸러요 |
| payload | JSON | NULL | 예: 끊김 사유, 재연결까지 걸린 시간, 방장 변경 사유(`RANDOM`·`INACTIVE`) | 상세 정보를 남겨 문의를 확인해요 |
| created_at | DATETIME(6) | NOT NULL |  | 방 활동 목록의 시각 표시와 순서예요 |

- 인덱스: `(room_id, created_at DESC)`
- 하트비트처럼 자주 생기는 값은 넣지 않아요.
- **90일 보관해요 (v0.4 확정).** 매일 새벽 정리 작업이 90일 지난 행을 지워요(8장). 원본 데이터가 아니라 문의 확인용이라서요.
- `SHARE_ON`·`SHARE_OFF`는 카메라 자리를 켜고 끈 기록이에요 (v0.7부터 화면 이름은 "카메라 영상").

#### ~~`room_invites`~~ — 초대 코드 (v0.7 삭제)

비밀번호 방과 공개 목록으로 바꾸면서 초대 코드·링크를 뺐어요. V5에서 `room_participations.invite_id`와 함께 지워요. 기능명세서 v1.2에서 FC-RM-100-002(코드로 입장)·FC-RM-140-005(초대 코드)가 삭제됐어요.

---

## 5. 코드 enum으로 두는 값 (테이블 아님)

규칙이 코드와 함께 바뀌고 git 이력이 곧 변경 기록이 되는 값이에요. 운영 중에 배포 없이 바꿔야 하면 그때 테이블로 옮겨요.

| enum | 값 | 쓰는 곳 |
|---|---|---|
| `Realm` (경지) | `SAMRYU`(삼류, 0) · `IRYU`(이류, 1,000) · `ILRYU`(일류, 3,000) · `JEOLJEONG`(절정, 8,000) · `CHOJEOLJEONG`(초절정, 15,000) · `HWAGYEONG`(화경, 30,000) · `HYEONGYEONG`(현경, 50,000) · `SAENGSAGYEONG`(생사경, 80,000) | `user_growth.realm_code`. 필요 내공은 PC13 예시 수치 |
| `Sect` (문파) | `HWASAN`(화산파). 문파가 늘면 값만 추가해요 | `users.sect_code`, `ranking_snapshots.sect_code` |
| `Place` (수련 장소) | 폐관: `CAVE`(폐관 동굴) · `CHAMBER`(은거 석실) · `WATERFALL`(폭포 석굴) / 운기: `PLUM` · `YARD` · `PAVILION` | `focus_sessions.place_code`, `training_setup` |
| `Track` (배경음) | `NONE` · `RAIN` · `WIND` | `user_settings.training_setup` |
| `SkyTime` | `CYCLE` · `CLOCK` · `TARGET` | `user_settings.training_setup` |
| `SubjectColor` | `PINE` · `CRIMSON` · `SAND` · `INK` | `subjects.color_key` |
| `PlanColor` | `RED`(빨강) · `ORANGE`(주황) · `YELLOW`(노랑) · `GREEN`(초록) · `BLUE`(파랑) · `NAVY`(남색) · `PURPLE`(보라) · `BLACK`(검정). 과목 색과 따로예요 | `plans.color_key`, `plan_series.color_key` |
| `TermsType` | `SERVICE` · `PRIVACY` · `AGE_14`(필수) · `MARKETING`(선택) | `user_terms_agreements.terms_type` |
| `RoomCategory` (v0.7) | `CERTIFICATE`(자격증) · `LANGUAGE`(어학) · `CIVIL_SERVICE`(공무원) · `NCS_JOB`(NCS·취업) · `CODING`(코딩) · `SELF_GROWTH`(자기계발) | `study_rooms.category` |
| `SeatDisplay` · `PetLook` (v0.7) | `CAMERA` · `PET` / `WHITE`(백호) · `GOLD`(금호) · `INK`(묵호) | `room_members.display_mode`, `pet_look` |
| `SolarTerm` (v0.7) | `IPCHUN`(입춘) · `USU`(우수) · `GYEONGCHIP`(경칩) · `CHUNBUN`(춘분) · `CHEONGMYEONG`(청명) · `GOGU`(곡우) · `IPHA`(입하) · `SOMAN`(소만) · `MANGJONG`(망종) · `HAJI`(하지) · `SOSEO`(소서) · `DAESEO`(대서) · `IPCHU`(입추) · `CHEOSEO`(처서) · `BAEKRO`(백로) · `CHUBUN`(추분) · `HALLO`(한로) · `SANGGANG`(상강) · `IPDONG`(입동) · `SOSEOL`(소설) · `DAESEOL`(대설) · `DONGJI`(동지) · `SOHAN`(소한) · `DAEHAN`(대한). 보너스 1.5배 | `solar_terms.term_code`, `session_rewards.event_code` |
| [`QuestCatalog`](../../backend/src/main/java/com/wuxiamate/quest/service/QuestCatalog.java) | [목록 v1](../../backend/src/main/resources/quest/catalog-v1.json) 일일 7개 중 4개 · 주간 40개 중 15개. 개정은 다음 기간부터 적용 | `quest_claims.quest_code`·`catalog_version` |
| `RealmTier` · `Motion` · `StoryChapter` (v0.7) | 경지 구간을 3등분한 `HASU`(하수) · `JUNGSU`(중수) · `GOSU`(고수), 단계마다 동작 1개(예: 삼류 포권례 · 마보 서기 · 검결지), 영웅담 7장(필요 단계 삼류 하수 · 삼류 하수 · 삼류 하수 · 삼류 중수 · 삼류 고수 · 이류 하수 · 일류 하수) | 저장 없음, 누적 내공으로 계산 |
| `AgentField` · `AgentJob` (v0.7) | `CERTIFICATE` · `LANGUAGE` · `SELF_GROWTH` · `NCS` / `STUDENT`(대학생) · `JOB_SEEKER`(취업 준비) · `EMPLOYEE`(직장인) · `CAREER_CHANGE`(이직 준비) | `study_curricula.field`, `job` |

프론트 값과 매핑: 과목 색 `청록·적갈·황토·남색` ↔ `PINE·CRIMSON·SAND·INK` / 배경음 `없음·빗소리·바람 소리` ↔ `NONE·RAIN·WIND`.

---

## 6. 삭제 정책

| 대상 | 방식 | 이유 |
|---|---|---|
| 시험 · 계획 · 반복 규칙 | **soft delete** (`deleted_at`) | 지난 기록 표시 유지 (M03) |
| 과목 | **하드 삭제** | 모든 곳에서 사라져요 (v0.3 확정). 지난 기록·계획의 과목은 비워지고(`SET NULL`), 시험 연결은 같이 지워져요 |
| 시험 × 과목 연결 | 바로 삭제 | 연결만 담은 행이에요 |
| 수련 세션 | 지우지 않음 (사용자 삭제 기능 없음). 1초 미만은 `status = DISCARDED` | 통계·보상과 얽혀 있어요 |
| 세션 이벤트 · 내공 원장 · 방 활동 · 약관 동의 | **지우지 않음** (추가만) | 원본·이력. 탈퇴 정리 때만 함께 지워요 |
| 구간(`focus_segments`) | 재계산할 때만 지우고 다시 만듦 | 계산 결과 |
| 합동 수련방 | `status = CLOSED` | 멤버·공지·활동 로그가 방을 가리켜요 |
| 방 멤버 | 그만두면 `left_at` (행은 남김) | 지난 공지·답변이 멤버 닉네임을 보여 줘요 (v0.7) |
| 방 공지 · 답변 | **soft delete** (`deleted_at`) | 방장·작성자가 지워요 (v0.7) |
| 랭킹 스냅숏 | 7일 지나면 삭제 | 계산 결과라 원장에서 다시 만들 수 있어요 (v0.7) |
| 국가자격 시험일정 · 24절기 | 덮어씀 (지우지 않음) | 공용 캐시예요. 내 시험은 `ON DELETE SET NULL`이라 캐시를 지워도 남아요 (v0.7) |
| 퀘스트 보상 · 학습 에이전트 커리큘럼 | 지우지 않음 | 원장·계획의 근거예요. 탈퇴 정리 때만 함께 지워요 (v0.7) |
| 타임랩스 영상 | 사용자 기기에서 삭제 | 서버에 없어요 |

**FK `ON DELETE`:** 하드 삭제를 거의 하지 않으므로 **기본은 `RESTRICT`**예요. 실수로 부모를 지우려 하면 DB가 거부해서 기록이 같이 날아가지 않아요. 예외로 세션의 하위(`session_events`, `focus_segments`), 사용자의 1:1 테이블(`user_settings`, `user_growth`), 연결 테이블(`exam_subjects`)은 `CASCADE`, 과목을 가리키는 `subject_id`(세션·계획·반복 규칙)는 `SET NULL`이에요.

**회원 탈퇴와 복구 (v0.3 확정)**

1. **탈퇴 신청:** `users.status = WITHDRAWN`, `withdrawn_at` 기록. 진행 중 수련은 그 시각으로 끝내고, 들어가 있는 방에서는 나가고 모든 방의 멤버에서 빠져요(`leave_reason = WITHDRAWN`, v0.7). 방장이던 방은 남은 멤버 중 무작위로 방장을 넘기고, 남은 멤버가 없으면 닫아요. 소셜 로그인 수단과 무호는 그대로 둬요. **로그인된 모든 브라우저의 세션을 지워요** (8장 로그인 유지).
2. **30일 안 복구:** 같은 소셜 계정으로 로그인하면 "탈퇴를 신청한 계정이에요" 화면에서 복구할 수 있어요. `status = ACTIVE`, `withdrawn_at = NULL`로 돌리면 기록·내공·무호가 그대로 돌아와요.
3. **새로 시작 (v0.3 확정):** 복구 화면에서 "새로 시작"을 고르면 옛 계정을 그 자리에서 정리하고 새로 가입해요. 같은 소셜 계정이 옛 계정에 묶여 있어서, 옛 계정을 먼저 지워야 새 계정을 만들 수 있어요. 30일 복구와 "새로 시작"을 둘 다 둬요 (v0.4 확정).
4. **30일이 지나면** 정리 작업(매일 새벽)이 사용자와 모든 하위 데이터를 하위 테이블부터 차례로 하드 삭제해요. 그 뒤에는 같은 소셜 계정으로 새로 가입할 수 있고 무호도 풀려요.
5. 탈퇴 신청 중인 계정은 랭킹에서 빠지고, 로그인·복구 외의 API는 막혀요.

---

## 7. 시간 · 날짜 규칙

- **한국 사용자만 대상이에요 (v0.3 확정).** 서비스 시간대는 `Asia/Seoul` 하나예요. v0.2의 `users.timezone`(집계 시간대)과 세션 `timezone` 스냅샷을 뺐어요. 서버 코드는 설정값 하나(`app.zone=Asia/Seoul`)를 `ZoneId`로 써요.
- **저장:** MyBatis가 Java `Instant`를 UTC `LocalDateTime`으로 바꿔 `DATETIME(6)`에 저장해요. 읽을 때는 UTC 오프셋을 붙여 `Instant`로 돌아와요. JDBC 연결 시간대는 `+00:00`이에요.
- **날짜만 있는 값:** 시험 날짜, 하루 목표 적용일, 반복 시작·종료일은 한국 날짜 `DATE`예요.
- **계획:** 시작·끝 시각(`DATETIME(6)`)이라 자정을 넘을 수 있어요 (4-3).
- **수련록 · 통계:** "한국 시간 그날 0시 ~ 다음 날 0시"를 UTC로 바꿔 `started_at` 인덱스로 찾아요.
- **자정을 넘는 세션:** `focus_segments`의 FOCUS 구간을 날짜 경계와 겹치는 만큼만 더해요.
  ```sql
  -- :from, :to = 한국 시간의 날짜 경계를 UTC로 변환한 값
  SELECT COALESCE(SUM(TIMESTAMPDIFF(SECOND,
                       GREATEST(g.started_at, :from), LEAST(g.ended_at, :to))), 0)
  FROM focus_segments g
  JOIN focus_sessions s ON s.id = g.session_id
  WHERE s.user_id = :userId AND s.status = 'ENDED' AND g.state = 'FOCUS'
    AND g.started_at < :to AND g.ended_at > :from;
  ```
- **순공은 실제 시간대, 내공은 끝난 날 (v0.6 확정):**
  - 순공(잔디 달력, 일별, **시간대별**, 과목별)은 위 쿼리처럼 `focus_segments`를 실제 시간대로 나눠 더해요. 23:30~00:30 수련은 23시 30분 + 0시 30분이에요. 시간대별도 시작 시각이 아니라 구간으로 나눠요.
  - 내공(랭킹, 오늘 얻은 내공)은 수련 한 번에 한 번 계산하는 값이라 나눌 수 없어서 **수련이 끝난 날**에 넣어요.
  - 수련록·기록 찾기의 날짜 묶음은 **시작한 날**이에요 (한 수련이 두 날짜에 나뉘어 보이지 않게).
- **이번 주 (v0.7):** 한국 시간 월요일 0시 ~ 다음 월요일 0시예요. 주간 퀘스트 기간과 이번 주 랭킹이 같은 경계를 써요.
- **절기 보너스 (v0.7):** 수련이 **끝난 날**(한국 날짜)이 절기인지 봐요. 내공과 같은 기준이에요.
- **일일 퀘스트 (v0.7):** 한국 날짜 0시에 바뀌어요. 진행도도 그날 끝난 수련으로 셈해요.

---

## 8. 구현 메모 (MyBatis · 마이그레이션 · 운영)

- **스키마:** MySQL 8.4 InnoDB의 초기 스키마는 [Flyway V1](../../backend/src/main/resources/db/migration/V1__init.sql)에서 만들어요. [V3](../../backend/src/main/resources/db/migration/V3__enforce_boolean_domains.sql)는 MySQL의 불리언 플래그를 0 또는 1로 제한해요. 이후 변경은 새 버전의 마이그레이션으로 적용하고 `flyway_schema_history`와 실제 MySQL 통합 테스트로 스키마와 SQL을 확인해요.
- **DAO:** 서비스 인터페이스의 구현체에서 트랜잭션을 관리하고, `@Mapper` DAO와 [XML 매퍼](../../backend/src/main/resources/mapper)가 쿼리를 실행해요. Java UUID와 UTC 시각은 타입 핸들러로 변환해요. JSON은 문자열로 전달하고 MySQL의 JSON 컬럼과 제약으로 형식과 구조를 확인해요.
- **동시 수정:** 버전이 있는 대상은 `UPDATE ... SET version = version + 1 ... WHERE ... AND version = #{version}`으로 수정해요. 갱신된 행이 없으면 버전 충돌을 확인해요.
- **생성 컬럼:** `focus_rate`와 `overflow_seconds`는 SELECT로 읽어요. 조건부 중복 방지 컬럼은 조건에 맞는 행에만 키를 만들어요. UNIQUE 인덱스는 여러 NULL을 허용해서 나머지 행의 이력을 보관할 수 있어요. [MySQL 생성 컬럼](https://dev.mysql.com/doc/refman/8.4/en/create-table-generated-columns.html)
- **입관과 이벤트:** 입관 시 사용자 행을 잠그고 세션과 START 이벤트를 한 트랜잭션에서 저장해요. 후속 이벤트 묶음 구현에서는 세션 행을 `SELECT ... FOR UPDATE`로 잠근 뒤 `seq` 배정과 `last_seen_at` 갱신을 같이 처리해요.
- **정기 작업 설계:** 매분 일시정지·연결 끊김 1시간인 세션을 자동 종료하고, 매일 새벽 탈퇴 30일 지난 계정과 90일 지난 방 활동 로그를 정리해요. 서버가 여러 대일 때는 작업 잠금을 사용하고, 조건부 UPDATE·DELETE로 재실행할 수 있게 구현해요. 반복 계획은 저장할 때 날짜별 행을 만들어요.
- **추가 기능 정기 작업 (v0.7):** 매시 정각 화산파 랭킹 스냅숏, 매일 새벽 7일 지난 스냅숏 삭제와 방장 미접속 위임, 매년 12월 1일 다음 해 24절기 받기(실패 시 매일 재시도). 국가자격 시험일정은 정기 작업 없이 요청 때 24시간 캐시를 확인해요.
- **외부 API (v0.7):** 공공데이터 서비스 키와 LLM API 키는 서버 설정에만 둬요. 공공데이터는 캐시, LLM은 규칙 기반 답변으로 대신해서 장애 때도 화면이 멈추지 않아요. 영물 길잡이는 사용자당 1분 10회로 제한해요(429 `TOO_MANY_REQUESTS`).
- **운영과 스테이징 DB 분리:** 같은 MySQL 서버를 사용해도 데이터베이스와 접속 계정을 분리해요 (예: `learningmate` / `learningmate_staging`). 스테이징 계정에는 운영 DB 권한을 부여하지 않아요.
- **백업 계획:** 운영·스테이징별로 매일 `mysqldump --single-transaction`으로 덤프를 만들고, 암호화한 뒤 rclone으로 Google Drive에 보관해요. 보관 주기는 일간 7개·주간 4개·월간 3개예요. 매달 빈 DB에 `mysql` 클라이언트로 복원해 확인해요. 특정 시점으로 복구해야 할 때는 덤프 시점의 위치와 MySQL 바이너리 로그를 보관하고 `mysqlbinlog`로 적용해요. [MySQL 백업 정책](https://dev.mysql.com/doc/refman/8.4/en/backup-policy.html)
- **로그인 유지 (v0.5 확정):** 한 번 로그인하면 새 탭·새 창, 브라우저를 닫았다 열어도, 서버를 다시 띄워도 로그인돼 있어요.
  - 세션 저장소: **Spring Session JDBC**. [Flyway V2](../../backend/src/main/resources/db/migration/V2__spring_session_mysql_table_names.sql) 적용 후 테이블 이름은 Spring Session JDBC의 MySQL 기본값인 `SPRING_SESSION`과 `SPRING_SESSION_ATTRIBUTES`예요. 세션 속성은 MySQL `BLOB`에 바이너리로 저장해요. 이 ERD의 20개 테이블에는 세지 않아요.
  - 기간: **마지막 사용부터 30일.** API를 쓸 때마다 30일이 다시 시작돼요 (`server.servlet.session.timeout: 30d`). 쿠키는 로그인할 때 한 번만 내려가서 요청마다 갱신되지 않으므로, 쿠키 수명(`Max-Age`)은 1년으로 넉넉히 두고 실제 유지 기간은 서버 세션 30일이 정해요. 수련 중 401이 나지 않는다는 기존 목표도 그대로 지켜져요.
  - 쿠키: 이름 `SESSION`, `HttpOnly`, `SameSite=Lax`, 배포 환경은 `Secure`. 쿠키 설정은 내장 서버가 뜰 때만 적용돼서 MockMvc 테스트로는 확인할 수 없어요 (`LoginSessionPersistenceTest`는 RANDOM_PORT). 로그인 직후 세션 id를 바꿔요(세션 고정 방지, 01 명세 그대로).
  - 세션에 사용자 id를 `PRINCIPAL_NAME_INDEX_NAME`으로 넣어 둬요. **탈퇴하면 그 사용자의 모든 세션을 한 번에 지워요.** 로그아웃은 지금 브라우저의 세션만 지워요.
  - 만료 세션 정리는 Spring Session이 스스로 해요 (기본 매분). 정기 작업 목록에 따로 넣지 않아요.
  - Redis를 들이게 되면 저장소만 Spring Session Redis로 바꾸면 돼요. 쿠키와 기간 규칙은 같아요.

---

## 9. 장애 · 버그 대응표

| 상황 | 막거나 고치는 장치 | 대응 |
|---|---|---|
| 이벤트 응답을 못 받아 같은 이벤트를 다시 보냄 | `UNIQUE (session_id, event_id)` | 저장하지 않고 200 (02 명세) |
| 입관 응답을 못 받아 다시 시작 | `UNIQUE (user_id, client_key)` | 같은 세션을 돌려줘요 |
| 탭 두 개에서 동시에 입관 | `active_user_id` 생성 컬럼의 UNIQUE | 하나는 409 |
| 다른 기기에서 진행 중 수련에 이벤트를 보냄 | `client_device_id` 비교 | 409 `SESSION_ON_OTHER_DEVICE`, 다른 기기는 출관만 |
| 출관 응답 유실 후 재시도 | `status = ENDED`면 저장된 결과 반환 + `session_rewards.session_id` UNIQUE + 원장 `initial_session_reward_id`의 UNIQUE | 기록 1건, 보상 1건 (M12) |
| 인터넷이 끊김 | 프론트 자동 일시정지 + 서버 2분 공백 규칙 | 끊긴 시간은 순공에 들어가지 않아요 |
| 브라우저를 닫거나 끊긴 채 돌아오지 않음 | `last_seen_at` + 매분 작업 | 1시간 뒤 마지막 연락 시각으로 자동 종료 (`CONNECTION_LOST`) |
| 일시정지한 채 잊고 떠남 | `state_changed_at` + 매분 작업 | 1시간 뒤 일시정지 시작 시각으로 자동 종료 (`PAUSE_TIMEOUT`) |
| 순공 계산기 버그 발견 | 원본 `session_events` + `calc_version` | 계산기 수정 → `calc_version` 올림 → 옛 버전 세션만 재계산, 구간 재생성 |
| 특정 프론트 빌드가 이벤트를 잘못 보냄 | `client_app_version` | 그 버전 세션만 골라 확인·재계산 |
| 보상 규칙 버그 · 규칙 변경 | `session_rewards.rule_version`, `calc_input` | 재판정 → 차액을 원장 `REWARD_ADJUST`로 |
| 잔액이 이상함 | 원장 합계 = 잔액 | 10장 점검 쿼리 1 → 원장 기준으로 캐시 복구 |
| 두 출관이 동시에 잔액 갱신 | `user_growth.version` | 충돌 시 재시도 |
| 프론트 시계가 틀림 | `occurred_at` vs `created_at` | 차이로 탐지. 미래 1분 초과는 거부 (02 명세) |
| 같은 시각 이벤트 순서가 뒤바뀜 | `session_events.seq` | 계산은 `(occurred_at, seq)` 순 |
| AI 오탐·누락 분석 | `source`, `payload`(검출기 버전·신뢰도) | 버전별 오탐 비교. 이미지는 없음 |
| 과목을 지움 | FK `SET NULL` · `CASCADE` | 지난 기록은 과목 없음으로, 시험 연결은 삭제. 기록 자체와 내공은 그대로 |
| 두 탭에서 같은 새 과목 이름을 동시에 입력 | 사용자 행 잠금 + 이름 조회와 UNIQUE | 과목 1개 |
| 두 탭에서 같은 계획·설정을 수정 | `version` | 나중 저장이 409 → 화면 새로고침 안내 |
| 두 탭에서 겹치는 계획을 동시에 저장 | 사용자 행 잠금 + 겹침 검사 | 하나만 저장 |
| 반복 계획 저장이 중간에 실패 | 규칙과 날짜별 행을 한 트랜잭션으로 + `UNIQUE (series_id, occurrence_date)` | 전부 저장되거나 하나도 안 돼요 |
| 출관하며 계획을 밀다가 실패 | 사용자 행 잠금 + 최종 배치 검사 + 한 트랜잭션 | 전부 밀리거나 하나도 안 밀려요 |
| 두 사람이 같은 무호를 동시에 고름 | `nickname_lower`의 UNIQUE | 한 명은 409 `NICKNAME_TAKEN` |
| 마지막 자리에 두 명이 동시에 멤버가 됨 | 방 행 `FOR UPDATE` | 한 명만 멤버 (409 `ROOM_FULL`) |
| 같은 방에서 두 사람이 같은 닉네임을 동시에 고름 | `(active_room_id, nickname_lower)` UNIQUE | 한 명은 409 `ROOM_NICKNAME_TAKEN` |
| "비밀번호를 맞게 넣었어요" | BCrypt 비교 + 방 활동 로그 | 방장이 비밀번호를 바꾼 시각(`ROOM_UPDATED`) 확인 |
| 퀘스트 [받기]를 두 번 누르거나 응답 유실 후 재시도 | `quest_claims` UNIQUE + 원장 `quest_claim_id` UNIQUE | 보상 1번, 두 번째는 저장된 결과 |
| 같은 시험 회차를 두 번 추가 | `exams.live_qualification_key` UNIQUE | 409 `EXAM_ALREADY_ADDED` |
| 공공데이터 API 장애·호출 한도 초과 | `qualification_schedules` 캐시 · `solar_terms` 계산값 | 마지막 캐시로 답함, 없으면 502 `PUBLIC_DATA_UNAVAILABLE` (직접 추가는 가능) |
| LLM 장애·이상한 형식 | 형식 검사 + 규칙 기반 대체 | 길잡이는 낱말 안내, 커리큘럼은 `generator = RULE` |
| 매시 랭킹 집계를 놓침 | 화면은 가장 최근 스냅숏 + 집계 시각 표시 | 다음 정각에 다시 집계, 원장에서 언제든 재생성 |
| 절기 날짜를 못 받음 | `solar_terms.source = CALC` | 계산값으로 보너스 적용, 받으면 `KASI`로 덮어씀 (날짜가 바뀌면 재판정) |
| "영상 공유에 동의한 적 없어요" | `video_consented_at`, `room_activity_logs` | 입장별 동의 시각과 카메라 켜고 끈 시각 확인 |
| 탈퇴하고 나서 마음이 바뀜 | `status = WITHDRAWN` 30일 유지 | 같은 소셜 계정으로 로그인해 복구 |
| 주소의 id를 바꿔 남의 기록을 찔러 봄 | UUID + 소유자 검사 | 추측할 수 없고, 맞혀도 404 |
| 실수로 사용자·과목 하드 삭제 시도 | FK `RESTRICT` | DB가 거부 |
| 스키마 변경 누락 또는 매퍼 SQL 불일치 | Flyway 이력 검사와 실제 MySQL 통합 테스트 | 마이그레이션 오류는 시작 시, SQL 불일치는 해당 테스트에서 확인 |
| DB를 통째로 잃음 | 매일 백업 + 매달 복원 연습 (8장) | 마지막 백업 시점으로 복원 |

---

## 10. 정합성 점검 쿼리

운영 중 하루 한 번(또는 문의가 왔을 때) 돌려서 **0건이어야 정상**인 쿼리예요. 나중에 배치로 옮겨요.

```sql
-- 1. 내공 잔액 캐시 ≠ 원장 합계
SELECT g.user_id, g.inner_power, COALESCE(SUM(l.amount), 0) AS ledger_sum
FROM user_growth g
LEFT JOIN inner_power_ledger l ON l.user_id = g.user_id
GROUP BY g.user_id, g.inner_power
HAVING g.inner_power <> COALESCE(SUM(l.amount), 0);

-- 2. 자동 종료 작업이 놓친 진행 중 세션 (1시간 넘게 연락 없음, 또는 일시정지 1시간 넘음)
SELECT id, user_id, current_state, state_changed_at, last_seen_at
FROM focus_sessions
WHERE status = 'ACTIVE'
  AND (last_seen_at < UTC_TIMESTAMP(6) - INTERVAL 65 MINUTE
       OR (current_state = 'PAUSED' AND state_changed_at < UTC_TIMESTAMP(6) - INTERVAL 65 MINUTE));

-- 3. 종료됐는데 보상 판정이 없는 세션
SELECT s.id
FROM focus_sessions s
LEFT JOIN session_rewards r ON r.session_id = s.id
WHERE s.status = 'ENDED' AND r.id IS NULL;

-- 4. 세션 순공 ≠ FOCUS 구간 합
SELECT s.id, s.focus_seconds, COALESCE(SUM(g.seconds), 0) AS segment_focus
FROM focus_sessions s
LEFT JOIN focus_segments g ON g.session_id = s.id AND g.state = 'FOCUS'
WHERE s.status = 'ENDED'
GROUP BY s.id, s.focus_seconds
HAVING s.focus_seconds <> COALESCE(SUM(g.seconds), 0);

-- 5. 지급 판정 금액 ≠ 그 판정에 걸린 원장 합계 (출관 항목만, 퀘스트 항목은 8번)
SELECT r.id, r.amount, COALESCE(SUM(l.amount), 0) AS ledger_sum
FROM session_rewards r
LEFT JOIN inner_power_ledger l ON l.session_reward_id = r.id
GROUP BY r.id, r.amount
HAVING r.amount <> COALESCE(SUM(l.amount), 0);

-- 6. (v0.6 삭제) 계획 자동 완료 누락 — 계획 완료 기능을 뺐어요

-- 7. 닫힌 방에 아직 들어가 있는 사람
SELECT p.id, p.room_id, p.user_id
FROM room_participations p
JOIN study_rooms r ON r.id = p.room_id
WHERE p.left_at IS NULL AND r.status = 'CLOSED';

-- 8. 퀘스트 보상 금액 ≠ 원장 (v0.7)
SELECT q.id, q.reward, l.amount
FROM quest_claims q
LEFT JOIN inner_power_ledger l ON l.quest_claim_id = q.id
WHERE l.id IS NULL OR l.amount <> q.reward;

-- 9. 멤버가 아닌데 방에 접속해 있는 사람 (v0.7)
SELECT p.id, p.room_id, p.user_id
FROM room_participations p
JOIN room_members m ON m.id = p.member_id
WHERE p.left_at IS NULL AND m.left_at IS NOT NULL;

-- 10. 정원보다 멤버가 많은 방 (v0.7)
SELECT r.id, r.capacity, COUNT(m.id) AS members
FROM study_rooms r
JOIN room_members m ON m.room_id = r.id AND m.left_at IS NULL
GROUP BY r.id, r.capacity
HAVING COUNT(m.id) > r.capacity;
```

---

## 11. 기존 명세와 달라진 점

**01 인증 — `users`**
- `id`: `BIGINT` → `UUID`
- 추가: `nickname` UNIQUE(중복 불가로 변경), `sect_code`, `role`, `status`, `withdrawn_at`, `updated_at`
- 이동: `terms_agreed_at` → `user_terms_agreements`(버전별 동의 이력)

**02 폐관 수련 — `focus_sessions`**
- `id`: `BIGINT` → `UUID`, 화면 번호는 `round_no`
- 이름 변경: `goal` → `title` (집중 목표 시간 `target_seconds`, 하루 목표와 헷갈리지 않게)
- 추가: `round_no`, `client_key`, `kind`, `subject_id`, `exam_id`, `plan_id`, `target_seconds`, `place_code`, `state_changed_at`, `end_reason`, `client_app_version`, `client_platform`, `last_seen_at`, `overflow_seconds`·`focus_rate`(생성 컬럼), `calc_version`, `calculated_at`, `version`, `updated_at`
- `status`에 `DISCARDED` 추가 · 조건부 생성 컬럼 `active_user_id`의 UNIQUE로 사용자당 진행 중 세션 1개 보장

**02 폐관 수련 — `session_events`**
- 추가: `seq`, `source`, `payload` · `event_id` UNIQUE 범위를 세션 안으로
- type 추가: `GOAL_REACHED`(멈추지 않음) · `PAUSE` 사유 추가: `OFFLINE`, `CONNECTION_GAP`, `HIDDEN`(화면 숨김)

**v0.2 → v0.3**
- 테이블 삭제: `user_achievements`(비급), `audit_logs`(운영자 기능), `room_members`(→ `room_participations`)
- 테이블 추가: `user_terms_agreements`, `user_daily_goals`, `exam_subjects`, `plan_series`, `room_participations`
- 컬럼 추가: `plans.series_id`·`occurrence_date`·`detached`·`color_key`·`starts_at`·`ends_at`·`pushed_by_session_id`, `session_rewards.base_minutes`·`multiplier`·`goal_reached`
- 컬럼 삭제: `users.timezone`, `users.terms_agreed_at`, `user_settings.daily_goal_minutes`, `subjects.deleted_at`, `exams.subject_id`, `plans.plan_date`·`start_minute`·`end_minute`, `focus_sessions.timezone`·`room_id`·`last_heartbeat_at`·`timelapse_status`, `session_rewards.base_amount`·`bonus_amount`, `inner_power_ledger.created_by`, `study_rooms.visibility`
- 이름 변경: `study_rooms.owner_id` → `host_id`(방장이 바뀔 수 있어요)
- 모든 PK `BIGINT` → `UUID`

**v0.6 → v0.7** (추가 기능 제안 반영, 기능명세서 v1.2, Flyway V5 초안 16장)
- 테이블 추가 8개: `qualification_schedules`, `study_curricula`, `solar_terms`, `quest_claims`, `ranking_snapshots`, `room_members`, `room_notices`, `room_notice_replies`
- 테이블 삭제: `room_invites` (초대 코드 → 비밀번호 방·공개 목록)
- 컬럼 추가: `exams.qualification_schedule_id`·`live_qualification_key`, `plans.curriculum_id`, `session_rewards.event_code`·`event_multiplier`, `inner_power_ledger.quest_claim_id`, `study_rooms.category`·`goal_minutes`·`password_hash`·`description`·`nickname_rule`, `room_participations.member_id`
- 컬럼 삭제: `room_participations.invite_id`
- 제약 변경: `study_rooms.capacity` 2~6 → 2~30 (기본 12), `inner_power_ledger.session_reward_id` NULL 허용 + 출처 CHECK, `entry_type`에 `QUEST_REWARD`, `room_participations.leave_reason`에 `QUIT`, `room_activity_logs.type` (`INVITE_REISSUED` 삭제, `MEMBER_JOINED`·`MEMBER_QUIT`·`NOTICE_POSTED` 추가)
- 규칙 변경: 보상 규칙 `v2`(절기 1.5배), 방은 계속 유지(멤버·그만두기), 방장 2분 위임 → 30일 미접속 위임, 랭킹은 화산파 개인 누적·이번 주 + 매시 스냅숏
- 반영: V4(`session_rewards.promoted_to_realm`, 사유 `BELOW_MIN_REWARD`)를 4-5 표에 적었어요

**v0.5 → v0.6** (기능명세서 v0.4의 결정 반영)
- `plans.completed_at` 삭제 — 계획 완료 기능 없음. 밀지 않는 계획은 "이미 수련한 계획"으로 바꿈
- `focus_sessions.mode`, `session_events.mode`, 이벤트 `MODE_CHANGE` 삭제 — 수동 모드 없음
- `focus_sessions.client_device_id` 추가 — 수련 중 다른 기기 차단
- `user_daily_goals.goal_minutes` CHECK 1~1440 → 60~1440
- `room_activity_logs.type`에 `ROOM_UPDATED` 추가 — 방장이 이름·정원 변경
- 수련록·기록 찾기를 "날짜 요약 먼저, 누르면 그날 목록"으로 (컬럼 변경 없음)
- 시간대별 순공도 실제 시간대로 나눔, 내공은 끝난 날 (7장)

**v0.4 → v0.5**
- `social_accounts`: `UNIQUE (user_id, provider)` → `UNIQUE (user_id)`. 소셜 계정 하나가 계정 하나예요. `users`와 1:1
- `room_participations.joined_at`: 방장 넘길 순서로 쓰지 않음 (무작위 위임)
- 로그인 세션 저장소 추가: Spring Session JDBC 테이블 2개 (ERD 밖, 8장)
- `focus_sessions`: 기록 찾기 조건 정리 (컬럼 변경 없음)

**v0.3 → v0.4**
- 테이블·컬럼 변경 없음. 남은 질문 11개를 모두 정했어요 (14장).
- 정기 작업 추가: 90일 지난 `room_activity_logs` 삭제 (8장)

**01·02 명세에 없던 테이블 (23개, v0.7 기준)**
`user_terms_agreements`, `user_settings`, `user_daily_goals`, `subjects`, `exams`, `exam_subjects`, `qualification_schedules`, `plan_series`, `plans`, `study_curricula`, `focus_segments`, `user_growth`, `session_rewards`, `inner_power_ledger`, `quest_claims`, `ranking_snapshots`, `solar_terms`, `study_rooms`, `room_members`, `room_participations`, `room_notices`, `room_notice_replies`, `room_activity_logs`

---

## 12. 도입 순서 (기획서 6장 개발 순서에 맞춤)

| 단계 | 테이블 | 화면 |
|---|---|---|
| 1. 공통 기반과 수동 세션 | `users`(컬럼 추가), `social_accounts`, `user_terms_agreements`, `user_settings`, `user_daily_goals`, `subjects`, `focus_sessions`, `session_events`, `focus_segments` | 로그인·가입·탈퇴 복구, 과목 관리, 폐관 수련·운기 조식, 수련록, 설정 |
| 2. 비전과 개인 학습 | `exams`, `exam_subjects`, `plan_series`, `plans` | 수련 일정(반복 포함), 다가오는 시험, 순공 통계 |
| 3. 그룹과 보상 | `user_growth`, `session_rewards`, `inner_power_ledger`, `study_rooms`, `room_participations`, `room_activity_logs` | 무인 상태판, 수련 상세 내공, 화산파 랭킹, 합동 수련방 |
| 4. 추가 기능 (v0.7, V5) | `qualification_schedules`, `study_curricula`, `solar_terms`, `quest_claims`, `ranking_snapshots`, `room_members`, `room_notices`, `room_notice_replies` + 컬럼 변경 | 국가자격 시험일정, 24절기 이벤트, 무인 성장·영웅담(테이블 없음), 퀘스트, 화산파 랭킹, 문파 그룹 스터디, 영물 길잡이(테이블 없음), 학습 에이전트 |

Flyway V1은 1~3단계 테이블과 외래 키를 모두 만들어요. 4단계는 V5 초안(16장)을 기능 구현 때 옮겨요. 현재 수련 API는 입관까지 구현되어 있어요. 계획 편집·겹침 검사와 출관 시 계획 이동은 2단계 기능에서 구현해요.

---

## 13. 팀이 정할 것

v0.3까지 나온 질문은 모두 정해서 14장에 옮겼어요. v0.7 추가 기능에서 생긴 질문은 아래와 같아요. 정하면 14장으로 옮겨요.

| # | 질문 | 기본안 (정하기 전까지 이대로 구현) |
|---|---|---|
| 1 | 영물 길잡이·학습 에이전트에 쓸 LLM 공급자와 모델 | 서버 설정으로 바꿀 수 있게 두고, 시연은 Claude 계열 소형 모델 |
| 2 | 공공데이터 서비스 키 발급 계정 | 팀 대표 계정으로 국가자격 시험일정·특일 정보 두 API 신청 |
| 3 | 방장 미접속 위임 기준일 | 30일 (FC-RM-900-020) |
| 4 | 랭킹 스냅숏 주기 | 매시 정각, 7일 보관 |

화면·동작 쪽 질문도 모두 정했어요. 결정은 14장 "기능명세서 결정" 표에 있고, 기능별 동작은 **기능명세서 v1.2** (`docs/project plan/LearningMate_기능명세서_v1.2.xlsx`)에 있어요.

---

## 14. 결정 기록

팀 대화에서 정한 내용이에요. 시안과 다르면 이 표가 우선이에요.

**추가 기능 결정 (v0.7, 기능명세서 v1.2 · 추가 기능 제안서)**

| # | 결정 | 반영한 곳 |
|---|---|---|
| 1 | 국가자격 시험일정은 공공데이터를 서버가 중계, 24시간 캐시. 같은 회차는 한 번만 내 시험으로 | `qualification_schedules`, `exams.qualification_schedule_id` |
| 2 | 24절기 날은 수련 현황에 절기 표시, 그날 끝난 수련 내공 1.5배 (보상 규칙 v2) | `solar_terms`, `session_rewards.event_*` |
| 3 | 영물 길잡이 질문·답변은 저장하지 않음, 사용자당 1분 10회 | 0장 |
| 4 | 학습 에이전트는 최대 한 주, 결과를 저장하고 수련 일정에 담을 때 겹치는 칸은 건너뜀 | `study_curricula`, `plans.curriculum_id` |
| 5 | 문파는 계속 유지되는 방: 공개 목록·카테고리·비밀번호(선택)·하루 목표·최대 30명·소개·공지·답변 | 4-6 |
| 6 | 방 안 닉네임과 상태 메시지, 자리 모습은 카메라 또는 영물 (카메라는 입장마다 동의) | `room_members` |
| 7 | 초대 코드·링크 삭제 (비밀번호 방으로 대체), 방장 2분 위임 삭제 → 30일 미접속 위임 | `room_invites` 삭제, 4-6 |
| 8 | 랭킹은 화산파 하나를 가정한 개인 랭킹, 누적·이번 주, 매시 정각 스냅숏 (문파 대 문파 삭제) | `ranking_snapshots`, 4-5 |
| 9 | 무인 성장은 경지 1~8 × 3단계, 정수 단계 외관 변화·중간 단계 동작. 영웅담은 단계로 열림. 둘 다 저장 없음 | 4-5, 5장 |
| 10 | 퀘스트는 일일 7개 중 4개, 주간 40개 중 15개. 목록은 코드, 받은 보상만 저장, 기간 지나면 소멸 | `quest_claims`, 원장 `QUEST_REWARD` |

**기능명세서 결정 (v0.6에서 반영, 기능명세서 v1.0에서 마무리)**

| # | 결정 | 반영한 곳 |
|---|---|---|
| 1 | 계획 완료 기능 삭제 (버튼·자동 완료 모두) | `plans.completed_at` 삭제 |
| 2 | 반복 계획은 "이 날만 지우기"만. 지난 날·이미 수련한 계획은 남김 | `plan_series` |
| 4 | 과목 관리에 [과목] [시험] 탭. 시험 탭 아래에 지난 시험 | 화면만 |
| 6 | 수련 중에는 다른 기기 차단 | `focus_sessions.client_device_id` |
| 7 | 수동 모드 없음(AI만). 타임랩스는 설정에서 켜고 끔 | `mode`·`MODE_CHANGE` 삭제, 0장 |
| 8 | 수련록·기록 찾기는 날짜 요약 먼저, 누르면 그날 목록. 월 '전체'는 날짜 10개씩, 최신·오래된 순. 태그·측정 방식 조건 삭제, 이름 검색 | `focus_sessions` |
| 10 | 연속 수련일 = 하루 목표를 채운 날이 이어진 수. 하루 목표 최소 60분 | `user_daily_goals`, `user_growth` |
| 11 | 무호 중복은 입력을 멈추면 확인 | `users` |
| 13 | 방장이 방 이름·정원을 나중에 변경 | `study_rooms`, `ROOM_UPDATED` |
| 14 | 알림 기능 없음 | — |
| 16 | 순공은 실제 시간대로 나눔, 내공은 끝난 날 | 7장 |
| 17 | 로그아웃은 확인 창, 수련 중이면 출관 후 로그아웃 | 화면만 |
| 5·9·12·15 | 기본안대로 (주간표 유지, 랭킹 상위 50 + 내 순위, 30일 뒤 unlink, P2P WebRTC) | — |
| 3 | "이후 모두 고치기"로 다시 만들 때 분리된 계획·이미 수련한 계획은 그대로, 겹치는 날은 건너뛰고 알림 | `plan_series` |
| 18 | 출관할 때 이번 수련의 계획과 이미 수련한 계획은 밀지 않음 | `plans` 밀기 규칙 |
| 19 | 연무장 "오늘 할 일" = 오늘 계획 중 끝 시각이 지나지 않은 것 + 실제 순공/목표 | `plans` |
| 20 | 시작한 기기가 사라지면 다른 기기에서는 출관만, 안 하면 1시간 뒤 자동 종료 | `focus_sessions.client_device_id` |

**v0.4 후속 질문 (1~3, v0.5에서 확정)**

| # | 결정 | 반영한 곳 |
|---|---|---|
| 1 | 소셜 계정마다 다른 계정. 계정 연결·연결 해제 기능 없음. 한 번 로그인하면 다른 탭·창, 브라우저 재시작 뒤에도 로그인 유지 (마지막 사용부터 30일) | `social_accounts`, 6장, 8장 |
| 2 | 방장은 넘기고 나감. ~~강제로 나가면(2분 안에 돌아오지 않으면) 연결된 참여자 중 무작위로 방장~~ (v0.7: 30일 미접속 위임) | `study_rooms`, `room_members` |
| 3 | 기록 찾기 조건: 기간 · 과목 · 시험 · 수련 방식 · 이름 · 영상 있음(기기). 정렬 최신 · 순공 · 내공 | `focus_sessions` |

**v0.3 남은 질문 (1~11, v0.4에서 확정)**

| # | 결정 | 반영한 곳 |
|---|---|---|
| 1 | 탈퇴 후 30일 복구는 그대로, 복구 화면에 "새로 시작"도 둠 | 6장 |
| 2 | 폐관 수련에서 목표를 채웠어도 집중률 70% 미만이면 0.5배만 (1.2배 없음) | `session_rewards` |
| 3 | 만 14세 미만은 가입 불가. 보호자 동의 절차 없음 | `user_terms_agreements` |
| 4 | 반복 계획 최대 기간 1년 | `plan_series.ends_on` |
| 5 | 문파끼리 비교는 내공 합계 | 4-5 |
| 6 | 1초 미만 세션은 `DISCARDED` (기본안) | `focus_sessions.status` |
| 7 | 방 활동 로그 90일 보관 (기본안) | `room_activity_logs`, 8장 |
| 8 | 경지 기준은 코드 enum (기본안) | 5장 `Realm` |
| 9 | Flyway 도입 (기본안) | 8장 |
| 10 | 집중률 분모에 판정 불가 시간 포함, 일시정지는 제외 (기본안) | `focus_sessions.focus_rate` |
| 11 | 재판정으로 내공이 줄어도 경지는 내리지 않음 (기본안) | `user_growth.realm_code` |

**v0.3 후속 질문 (1~19)**

| # | 결정 | 반영한 곳 |
|---|---|---|
| 1 | 30초마다 묶어 보내고 중요한 순간은 바로. 2분 공백은 순공 제외, 1시간이면 자동 종료 | 4-4 전송 주기 |
| 2 | ~~문파 랭킹: 문파끼리 + 문파 안 개인. 내공 기준, 오늘 · 이번 달 · 누적~~ (v0.7: 화산파 개인 누적·이번 주). 하루 상한 없음 | 4-5 |
| 3 | ~~계획 완료: 버튼 + 목표 순공을 채우면 자동~~ (v0.6에서 기능 삭제) | ~~`plans.completed_at`~~ |
| 4 | 계획의 실제 순공은 그 계획에서 한 수련의 합 | `plans` |
| 5 | 출관할 때 겹치는 미완료 계획을 뒤로 밀기 (v0.6: 완료 대신 이미 수련한 계획을 안 밀기) | `plans.pushed_by_session_id` |
| 6 | 계획 과목과 시험 과목이 달라도 막지 않음 | — |
| 7 | 타임랩스는 기기에만. 출관 후 PC·휴대폰에 저장하는 버튼. 서버에는 아무것도 남기지 않음 | `focus_sessions.timelapse_status` 삭제, 0장 |
| 8 | 입력 길이는 ERD 기준으로 프론트를 맞춤 | 15장 |
| 9 | 운기 조식 1배(0.5배 없음). 폐관은 목표를 채우면 1.2배, 집중률 70% 미만이면 0.5배 | `session_rewards` |
| 10 | 자동 종료된 수련은 자동 종료 시각까지만 보상 | `session_rewards` |
| 11 | 무호는 영문 대소문자를 구분하지 않음. 변경 횟수 제한 없음 | `users` |
| 12 | 만 14세 이상 확인과 마케팅 수신 동의 추가 | `user_terms_agreements` |
| 13 | 탈퇴 후에는 새로 시작 | 6장 (v0.4 1번에서 확정) |
| 14 | 반복 계획은 종료일 필수 | `plan_series.ends_on` |
| 15 | 계획 색 8색, 과목 색과 따로 | 5장 `PlanColor` |
| 16 | 방장은 넘기고 나감 | `study_rooms.host_id` |
| 17 | 방 정원은 방장이 고름 (v0.7: 2~30명) | `study_rooms.capacity` |
| 18 | 화면이 숨겨지면 일시정지 | `session_events` `PAUSE`(`HIDDEN`) |
| 19 | 지운 과목은 모든 곳에서 사라짐 | `subjects` 하드 삭제, FK `SET NULL` |

**v0.2 질문 (1~43)**

| # | 결정 | 반영한 곳 |
|---|---|---|
| — | `color_key`는 사용자가 고르고 서버에 저장 / 태그 삭제 / 시작 모드 삭제(항상 AI로 시작) / 집중률은 생성 컬럼 | v0.2 |
| 1 | 온라인일 때만 측정 (끊기면 자동 일시정지) | 4-4 전송 주기 |
| 2 | ~~문파 방은 그때그때 여는 방~~ (v0.7: 계속 유지되는 방) | 4-6 |
| 3 | 목록에 없는 과목 이름은 서버가 자동으로 만듦 | `subjects` |
| 4 | 운영자 관리 기능 없음. 개발 단계에는 슈퍼 계정 admin 하나. 로그 분석 페이지는 따로 제작 | `users.role`, `audit_logs` 삭제 |
| 5 | 수련록 수정은 이름·과목·시험·메모만. 내공 그대로, 이력 없음 | 4-4 |
| 6 | 한국 사용자만. 시간대·나라 관련 기능 전부 제거 | 7장 |
| 7 | 통계에 문파 랭킹 추가. 문파는 우선 화산파만 | `users.sect_code`, 4-5 |
| 8 | 무호 중복 불가, 설정에서 변경 가능 | `users` |
| 9 | 약관 동의 버전 기록 | `user_terms_agreements` |
| 10 | 탈퇴 후 30일 안에 복구 가능 | 6장 |
| 11 | 마지막 수련 환경은 서버에 저장 (카메라 제외) | `user_settings` |
| 12 | 지난날은 그때의 하루 목표로 판단 | `user_daily_goals` |
| 13 | 과목 이름은 대소문자 구분 | `subjects` |
| 14 | 지운 과목은 되살리지 않음. 삭제할 때 확인 창 | `subjects`, 15장 |
| 15 | 과목 개수 한도는 화면에 없음 (내부 1,000개) | `subjects` |
| 16 | 시험 하나에 과목 여러 개 | `exam_subjects` |
| 17 | 시험일 다음 날 자동으로 사라짐 | `exams` |
| 18 | 가입할 때 기본 과목 없음 | — |
| 20 | 자정을 넘는 계획은 다음 날로 이어짐 | `plans.starts_at`·`ends_at` |
| 21 | 반복 계획(매일, 고른 요일)과 계획 색 | `plan_series`, `color_key` |
| 25 | 계획은 자유롭게 수정 (지난 날짜, 완료한 계획 포함. v0.6에서 완료 기능 삭제) | `plans` |
| 26 | 계획 시간이 겹치지 않게 막음 | 계획 쓰기 트랜잭션에서 사용자 행 잠금과 겹침 검사 |
| 27 | 목표를 넘겨도 안내만 하고 이어감. 넘친 시간 표시 | `overflow_seconds` |
| 28 | 일시정지 최대 1시간, 넘으면 자동 종료 | `end_reason = PAUSE_TIMEOUT` |
| 29 | 순공은 폐관 수련·운기 조식을 마친 뒤에만 반영 | 4-4 |
| 31 | 모바일 웹으로 테스트·시연, 카메라 사용 | `client_platform` |
| 32 | 수련 기록 삭제 기능 없음 | 6장 |
| 33 | 내공은 쌓이기만 | 4-5 |
| 34 | 운기 조식은 시간만큼, 폐관 수련은 더 많이 (세부는 후속 9번) | `session_rewards` |
| 35 | 비급 삭제 (같은 이유로 무공 성취·칭호·장소 해금도 뺌: 프론트에 없음) | `user_achievements` 삭제 |
| 36 | ~~초대 코드는 24시간~~ (v0.7 초대 코드 삭제) | ~~`room_invites.expires_at`~~ |
| 37 | ~~방은 코드로만 입장~~ (v0.7: 공개 목록 + 비밀번호 방) | `study_rooms.password_hash` |
| 38 | 내보내기(추방) 기능 없음 | `room_participations` |
| 39 | 영상 공유 동의는 방에 들어갈 때마다 | `room_participations.video_consented_at` |
| 40 | 방 채팅 없음 | — |
| 41 | ~~방 정원 최대 6명~~ (v0.7: 최대 30명) | `study_rooms.capacity` |
| 42 | 순번 id를 밖에 드러내지 않음 | 모든 PK UUID, `round_no` |
| 43 | 세션 이벤트는 기간 없이 보관 | `session_events` |

---

## 15. 프론트에 반영할 것

ERD 결정 때문에 화면이 바뀌어야 하는 곳이에요.

**입력 길이를 ERD에 맞춰요 (v0.3 확정)**

| 항목 | 지금 화면 | ERD (맞출 값) |
|---|---|---|
| 무호 | 가입 화면 입력칸 40자 (안내 문구는 2~12자) | 2~12자 |
| 과목 이름 | 과목 관리 40자 / 계획 추가·수련록 수정의 과목 칸 30자 | 40자 |
| 계획 이름 | 계획 추가 60자 | 100자 |
| 수련 이름 | 수련록 수정 60자 | 100자 |
| 시험 이름 | 제한 없음 | 40자 |
| 합동 수련방 이름 | 방 만들기 40자 | 40자 (그대로) |
| 방 소개 · 첫 공지 · 닉네임 규칙 (v0.7) | 200자 · 300자 · 60자 | 같음 (그대로) |
| 방 닉네임 · 상태 메시지 (v0.7) | 12자 · 30자 | 2~12자 · 30자 (그대로) |
| 공지 답변 (v0.7) | 200자 | 200자 (그대로) |

**화면별 변경**

- **계정:** 설정의 "계정 연결" 영역 삭제(소셜 계정마다 다른 계정) / 로그인 유지: 새 탭에서 열어도 `/me`로 바로 연무장 / 가입 화면에 약관 4개(이용약관·개인정보·만 14세 이상 필수, 마케팅 선택) / 설정에서 무호 변경(겹치면 안내)과 마케팅 수신 켜고 끄기 / 탈퇴 신청 후 로그인하면 "복구" · "새로 시작" 화면 / 설정에서 시간대 값 제거 / 무호는 입력을 멈추면 중복 확인 / 하루 목표 최소 60분 / 로그아웃 확인 창(수련 중이면 출관 후 로그아웃) / 설정에 타임랩스 촬영 켜기·끄기
- **분류:** 과목 관리에 [과목] [시험] 탭 새로 (지금은 시험을 만들고 고치는 화면이 없음). 시험 탭 위는 다가오는 시험, 아래는 지난 시험(접기) / 과목 삭제 확인 창("이 과목이 모든 기록과 통계에서 사라져요") / 시험에 과목 여러 개 고르기 / 시험일 다음 날 "다가오는 시험"에서 숨기기
- **계획:** 끝 시각이 시작보다 이르면 다음 날로 이어지는 계획 / 반복 계획(매일·요일, 종료일 필수, 겹쳐서 건너뛴 날 안내, "이 날만"·"이후 모두" 고치기) / 계획 색 8개 / **"계획 완료 처리" 버튼과 완료 상태 삭제**, 계획마다 실제 순공/목표 / 반복 계획은 "이 날만 지우기"만 / 출관 후 "계획 n개가 뒤로 밀렸어요" 안내 / 일정표에 계획 없이 한 수련 칸
- **수련:** 목표에 닿아도 멈추지 않고 안내 창 / 수련 현황에 넘친 시간 / 일시정지 1시간 자동 종료 / 인터넷이 끊기거나 화면이 숨겨지면 자동 일시정지 / 보상 계산식(폐관 목표 달성 1.2배, 폐관 집중률 70% 미만 0.5배, 운기 1배) / 화면 번호를 회차("제 n회")로 / 수동 측정 없음: 카메라가 끊기면 "카메라 다시 연결" / 다른 기기에서 수련 중이면 입관 막기
- **타임랩스:** 영상은 `localStorage`가 아니라 **IndexedDB**에 저장(최근 10개 · 합계 500MB, 넘으면 오래된 것부터 지우기 전에 알림) / 출관 후 "기기에 저장" 버튼(PC는 파일 내려받기, 휴대폰은 공유 시트로 사진 앱 저장) / "영상 있음" 표시와 필터는 그 기기에 영상이 있는지로 판단
- **수련록:** 수정 폼의 태그 칸과 태그 필터 삭제 / 달력은 날짜별 요약만 먼저, 날짜를 누르면 그날 목록 / 기록 찾기: 연도·월(전체 가능) · 과목 · 시험 · 수련 방식 · 수련 이름 · 영상 있음, 결과는 날짜 목록 → 누르면 그날 기록, 월 전체면 날짜 10개씩 페이지와 최신·오래된 순 / 측정 방식 조건 삭제
- **통계:** ~~문파 랭킹 (문파끼리 · 문파 안 개인, 오늘 · 이번 달 · 누적)~~ → 사이드탭 [랭킹] 화면 (v0.7) / 시간대별 순공을 시작 시각이 아니라 실제 시간대로
- **문파 (v0.7 개편, Vue 반영 완료):** 카테고리별 방 목록 / 방 만들기(이름·카테고리·하루 목표·정원 2~30·비밀번호·소개·첫 공지·닉네임 규칙) / 입장 준비(비밀번호·닉네임 규칙·방 닉네임·상태 메시지·카메라 또는 영물) / 정원만큼 자리 배치 / 공지와 답변 / 초대 코드·링크 삭제. 남은 일: 방 API·WebSocket 연결, [방 그만두기]·방장 [방 설정] 화면
- **퀘스트와 성장 연동** · 수련록 메모와 실적을 서버에서 집계해요. 퀘스트의 수령 결과와 성장 요약을 캐릭터, 오늘 내공, 무인 성장과 영웅담에서 함께 사용해요. 랭킹은 다음 정각 집계에 반영해요.
- **기타 추가 기능** · 과목 관리 시험 탭의 [시험 정보 찾기], 수련 현황 날짜·시각·절기, 연무장 영물과 말풍선, 수련 일정의 학습 에이전트

---

## 16. 추가 기능 마이그레이션 초안 (Flyway V5)

v0.7의 테이블·컬럼 변경을 한 파일로 모은 초안이에요: [`docs/backend/sql/V5__additional_features.draft.sql`](sql/V5__additional_features.draft.sql)

- Flyway 경로 밖이라 지금 서버를 띄워도 적용되지 않아요. 기능을 구현할 때 `backend/src/main/resources/db/migration/V5__additional_features.sql`로 옮겨요.
- **검증 (2026-12-10):** 빈 MySQL 8.4 데이터베이스에 V1 → V2 → V3 → V4 → V5 초안을 차례로 적용해 오류 없이 테이블 27개(+ 로그인 세션 2개)가 생겼어요. 이어서 제약 12가지를 실제 INSERT로 확인했어요.

| # | 확인한 제약 | 결과 |
|---|---|---|
| 1 | 같은 방에서 대소문자만 다른 닉네임 (`청연_SQL` / `청연_sql`) | 거부 (`uk_room_members_nickname`) |
| 2 | 한 사람이 같은 방 멤버 두 번 | 거부 (`uk_room_members_user`) |
| 3 | 그만둔 멤버의 닉네임을 다른 사람이 사용 | 허용 |
| 4 | 정원 31명 | 거부 (`ck_study_rooms_capacity`) |
| 5 | 같은 날 같은 퀘스트 보상 두 번 | 거부 (`uk_quest_claims_once`) |
| 6 | 주간 퀘스트 기간 시작이 월요일이 아님 | 거부 (`ck_quest_claims_monday`) |
| 7 | 퀘스트 받기 1건에 원장 두 줄 · 출처 없는 출관 항목 | 거부 (`uk_inner_power_ledger_quest_once`, `ck_inner_power_ledger_source`) |
| 8 | 같은 시험 회차 두 번 추가 · 지운 뒤 다시 추가 | 거부 · 허용 (`uk_exams_live_qualification`) |
| 9 | 이번 주 스냅숏에 주 시작일 없음 | 거부 (`ck_ranking_snapshots_period_start`) |
| 10 | 없는 절기 코드 | 거부 (`ck_solar_terms_code`) |
| 11 | 방 닉네임 1자 | 거부 (`ck_room_members_nickname`) |
| 12 | 멤버 자리로 입장 기록 추가 | 허용 (`member_id` FK) |

- 전제: 합동 수련방 API가 아직 없어 `study_rooms`·`room_participations`에 행이 없어요. 행이 생긴 뒤에 적용한다면 `member_id`를 채우는 데이터 옮기기 단계를 먼저 넣어요.
- 새 테이블 중 사용자 데이터(`study_curricula`, `quest_claims`, `ranking_snapshots`, `room_members`, `room_notices`, `room_notice_replies`)는 탈퇴 계정 정리(`AccountPurgeService`)의 삭제 순서에 등록해요. 공용 캐시(`qualification_schedules`, `solar_terms`)는 대상이 아니에요.
