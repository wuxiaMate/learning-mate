# 02. 폐관 수련(집중 세션) + 카메라 감지 명세 (v0.1 초안)

> 관련 화면: PC05 폐관 준비 · PC06 폐관 수련 · PC07 상태 정의 · PC08 수련 결과
> 관련 기능: M01 순공 타이머 · M05 카메라 상태 감지
> 입관 API와 출관 보상 미리보기·조회 API, 정산 서비스는 구현됐어요. 이어하기·측정 이벤트·출관·상세 조회는 후속 설계예요. 저장 구조와 최신 제품 결정은 [ERD 4-4장](00-erd.md)을 따라요.
> 처음 읽을 때는 **한눈에 보기 → 2. 상태 → 4. 시간 계산 → 6. API 목록**만 보면 돼요.

## 한눈에 보기

- 폐관(세션)을 시작하면, **상태가 바뀔 때마다** 프론트가 이벤트를 보내요. 출관(종료)할 때 서버가 그 이벤트들로 순공 시간을 계산해서 확정해요.
- **카메라 영상과 프레임은 서버로 오지 않아요.** 얼굴 검출은 브라우저(MediaPipe)가 하고, 서버는 "몇 시에 어떤 상태가 됐다"만 받아요.
- 서버가 하는 일은 두 가지예요: **이벤트 검증·저장**과 **시간 계산**.

## 1. 화면 용어 ↔ 코드 이름

| 화면 | 코드 | 의미 |
|---|---|---|
| 폐관 수련 | `FocusSession` | 집중 세션 1회 |
| 입관 / 출관 | start / end | 시작 / 종료 |
| 순공 | `focusSeconds` | 집중으로 인정된 시간 |
| 수련 일지 | `SessionEvent` | 상태 변화 기록 |

---

## 2. 수련 방식과 상태 (PC07)

`kind`는 목표가 있는 폐관 수련(`SECLUSION`)과 목표 없이 하는 운기 조식(`BREATHING`)을 구분해요. 두 방식 모두 브라우저 카메라로 집중 상태를 판정해요.

| 화면 | state | 언제 | 순공에 합산 |
|---|---|---|---|
| 수련 중 (재실) | `FOCUS` | 시작·재개 시, AI가 재실로 판정 시 | **O** |
| 자리 이탈 | `AWAY` | AI: 얼굴 미검출이 30초를 넘음 | X |
| 판정 불가 | `UNKNOWN` | AI: 저조도·가림·카메라 끊김 | X |
| 일시정지 | `PAUSED` | 사용자가 일시정지 (Space) | X |

- **규칙은 하나예요: 순공 = FOCUS였던 시간의 합.**

## 3. 이벤트

| type | 바뀌는 상태 | 보내는 곳 |
|---|---|---|
| `START` | FOCUS | 서버가 입관 API에서 자동 기록 |
| `FOCUS` | FOCUS | 재개 또는 AI 재실 판정 |
| `AWAY` | AWAY | AI 판정 |
| `UNKNOWN` | UNKNOWN | AI 판정 (`reason` 필수) |
| `PAUSE` | PAUSED | 일시정지 버튼, 화면 숨김, 연결 끊김 |
| `GOAL_REACHED` | — | 폐관 목표 도달 시 안내 |
| `END` | — | 서버가 출관 시 기록 |

`UNKNOWN`의 `reason`에는 `LOW_LIGHT`(저조도), `OCCLUDED`(가림), `CAMERA_LOST`(카메라 끊김) 등이 있어요. 코드 목록은 [ERD 5장](00-erd.md)을 따라요.

### 프론트·AI 파트와 합의할 것

- 감지는 5fps로 돌지만, **이벤트는 상태가 바뀔 때만 한 번** 보내요. 프레임마다 API를 부르면 안 돼요.
- `AWAY`의 `occurredAt`은 **얼굴이 처음 안 보인 시각**이에요. 이탈 확정은 30초 뒤에 되지만, 이탈 구간은 사라진 순간부터 계산해요.
- 복귀는 얼굴이 2초 연속 검출되면 `FOCUS`로 보내요. `occurredAt`은 다시 보인 시각이에요.
- `eventId`는 프론트가 `crypto.randomUUID()`로 만들어요. 응답을 못 받으면 **같은 eventId로 재시도**해요.
- 후속 이벤트 전송은 30초 묶음과 하트비트로 보내요. 일시정지·재개·출관·화면 숨김은 바로 보내요. [ERD 4-4장](00-erd.md)
- 시각은 오프셋을 포함한 ISO-8601로 보내요. 예: `2026-11-24T14:00:00+09:00`
- **모든 시각은 프론트 시계 기준이에요.** 한 세션 안에서는 같은 시계를 써야 구간 계산이 맞아요. 서버는 "지금보다 1분 넘게 미래인 시각"만 막아요.

## 4. 시간 계산 (서버의 핵심 로직)

1. 세션 이벤트를 `occurredAt`과 `seq` 순서로 정렬해요.
2. 각 이벤트부터 **다음 상태 변경 이벤트**(또는 종료 시각)까지를 한 구간으로 봐요.
3. 구간의 상태별로 초를 더해요. `GOAL_REACHED`는 안내 이벤트라 같은 상태 구간을 나누지 않아요.
4. 시작·끝 시각을 초 단위로 내리고, 길이가 0인 구간은 제외해요. `awayCount`는 길이가 있는 AWAY 구간 수예요.

**예시 1 — M01 완료 기준**

| 시각 | 이벤트 | 다음 이벤트까지 | 순공 |
|---|---|---|---|
| 14:00:00 | START | FOCUS 60초 | +60 |
| 14:01:00 | PAUSE | PAUSED 30초 | 0 |
| 14:01:30 | FOCUS | FOCUS 30초 | +30 |
| 14:02:00 | END | | **90초** |

**예시 2 — M05 완료 기준**

| 시각 | 이벤트 | 다음 이벤트까지 | 결과 |
|---|---|---|---|
| 14:00:00 | START | FOCUS 10분 | focus +600 |
| 14:10:00 | AWAY (14:10:30에 확정되어 전송됨) | AWAY 2분 | away +120, awayCount 1 |
| 14:12:00 | FOCUS | FOCUS 8분 | focus +480 |
| 14:20:00 | END | | **focus 1080 / away 120 / awayCount 1** |

> 이 계산은 `SessionTimeCalculator` 같은 **DB와 무관한 순수 클래스**로 만들어요. 그러면 위 두 표를 그대로 JUnit 테스트로 옮길 수 있어요. 가장 중요한 로직을 DB 없이 먼저 검증하는 거예요.

진행 중인 세션도 같은 계산기를 써요. 2분 넘게 서버에 소식이 없으면 마지막 수신 시각부터의 공백을 순공에 더하지 않아요. 허용된 클라이언트 시각 차이로 이미 저장된 이벤트가 마지막 수신보다 뒤에 있으면 그 시각까지 반영해요. 활성 조회는 계산 결과를 저장하지 않아요.

종료 결과를 저장할 때는 `focus_segments`를 다시 만들고 상태별 초, 이탈 횟수, `calc_version`, `calculated_at`을 같은 트랜잭션에서 갱신해요. 수동 출관에서 세션 상태와 종료 시각도 같은 트랜잭션에서 확정해요.

## 5. DB

MySQL 8.4 테이블 전체 정의는 [ERD 4-4장](00-erd.md)과 [Flyway V1](../../backend/src/main/resources/db/migration/V1__init.sql)에 있어요.

| 테이블 | 입관에서 사용하는 데이터 |
|---|---|
| `focus_sessions` | Java가 생성한 UUIDv7 식별자, 사용자, 회차, 입관 멱등 키(`client_key`), 기기, 수련 방식·이름·목표 시간·장소, `ACTIVE`/`FOCUS` 상태, 입관 시각 |
| `session_events` | Java가 생성한 UUIDv7 식별자, 세션, 이벤트 키(`event_id`), 순번(`seq`), `START` 종류, `USER` 출처, 발생·수신 시각 |

- UUID 컬럼은 `CHAR(36) CHARACTER SET ascii COLLATE ascii_bin`이고 API는 UUID 문자열을 사용해요.
- MyBatis는 Java `Instant`를 UTC `LocalDateTime`으로 변환해 `DATETIME(6)`에 저장해요. 달력 날짜에는 한국 시간 기준 `DATE`를 사용해요.
- 한 사용자에 하나의 진행 중 세션은 생성 컬럼 `active_user_id`의 UNIQUE로 보장해요. `(user_id, client_key)`의 UNIQUE는 입관 재시도를, `(session_id, event_id)`와 `(session_id, seq)`의 UNIQUE는 이벤트 중복과 순번 충돌을 막아요.
- 이벤트의 `payload`는 카메라 신뢰도 같은 진단값을 담는 JSON이에요. 영상과 이미지 데이터는 브라우저에서만 처리해요.

## 6. API 목록

모든 API는 로그인이 필요해요 (01 명세 8장의 인터셉터와 `@LoginUser`). **다른 사람의 세션에 접근하면 404**예요 (세션이 있는지조차 알려주지 않아요).

| 메서드 | 경로 | 설명 |
|---|---|---|
| POST | `/api/sessions` | 입관 (시작) |
| GET | `/api/sessions/active` | 진행 중인 세션 (새로고침·로그인 직후 복구) |
| POST | `/api/sessions/{id}/events` | 상태 변화 기록 |
| POST | `/api/sessions/{id}/end` | 시작 기기에서 수동 출관 |
| POST | `/api/sessions/{id}/end-from-other-device` | 같은 계정의 다른 기기에서 명시적으로 출관 |
| GET | `/api/sessions/{id}` | 결과 + 수련 일지 · 후속 설계 |

## 7. API 상세

### 7-1. `POST /api/sessions` — 입관 (구현)

요청:

```json
{
  "clientKey": "f4583f66-830e-4f82-a884-91034311ac40",
  "clientDeviceId": "0c9f905e-0718-414a-8b68-6b9940c8d9e1",
  "kind": "SECLUSION",
  "title": "정규화 개념 정리 (1NF~BCNF)",
  "planId": "019abfb9-0000-7000-8000-123456789def",
  "targetSeconds": 1800,
  "placeCode": "CAVE",
  "startedAt": "2026-11-24T14:00:00+09:00"
}
```

`targetSeconds`는 폐관 수련에서 60~10800초이고, 운기 조식에서는 `null`이에요. `placeCode`는 수련 방식에 맞춰 선택해요 (`CAVE`·`CHAMBER`·`WATERFALL` / `PLUM`·`YARD`·`PAVILION`).

`planId`는 선택 값이에요. 연결할 경우 사용자가 소유한 삭제되지 않은 계획 ID를 보내요.

1. 트랜잭션에서 사용자 행을 잠그고, 동일 사용자와 `clientKey`로 입관 기록을 찾아요. 같은 기기의 재시도면 기존 세션을 `200`으로 반환해요.
2. 진행 중인 다른 세션이 있는지 확인하고, 없으면 사용자별 회차를 정해 `ACTIVE`/`FOCUS` 세션과 `START` 이벤트를 함께 저장해요.
3. 새로 저장되면 `201`을 반환해요. 다음 예시는 공통 응답의 `data`예요.

```json
{
  "id": "019abfb9-0000-7000-8000-123456789abc",
  "roundNo": 1,
  "kind": "SECLUSION",
  "status": "ACTIVE",
  "currentState": "FOCUS",
  "title": "정규화 개념 정리 (1NF~BCNF)",
  "planId": "019abfb9-0000-7000-8000-123456789def",
  "targetSeconds": 1800,
  "placeCode": "CAVE",
  "startedAt": "2026-11-24T05:00:00Z"
}
```

| 상황 | 상태 | code |
|---|---|---|
| 필수 값 누락, 잘못된 수련 방식·장소·목표 조합, `startedAt`이 서버 시각보다 1분 넘게 미래 | 400 | `VALIDATION_FAILED` |
| 연결하려는 계획을 조회할 수 없음 | 404 | `PLAN_NOT_FOUND` |
| 진행 중인 세션이 있거나, 같은 `clientKey`를 다른 기기에서 재시도 | 409 | `SESSION_ALREADY_ACTIVE` |

입관 트랜잭션과 SQL을 따라볼 수 있어요. [FocusSessionServiceImpl](../../backend/src/main/java/com/wuxiamate/focus/service/FocusSessionServiceImpl.java) · [FocusSessionDao.xml](../../backend/src/main/resources/mapper/FocusSessionDao.xml) · [SessionEventDao.xml](../../backend/src/main/resources/mapper/SessionEventDao.xml)

### 7-2. `GET /api/sessions/active` — 진행 중인 세션

입관에 사용한 기기 UUID를 clientDeviceId 쿼리로 보내요.

| 상태 | 응답 |
|---|---|
| 같은 계정과 같은 기기에 활성 세션이 있음 | 200과 세션 정보, 서버 마지막 수신 시각 `lastSeenAt`, 서버 누적 순공 `focusSecondsSoFar` |
| 활성 세션이 없음 | 200과 data: null |
| 같은 계정의 활성 세션이 다른 기기에 있음 | 409 SESSION_ON_OTHER_DEVICE, `error.details.sessionId`에 출관 대상 ID |

서버 누적 순공은 4장의 계산으로 얻어요. 현재 프론트는 같은 UUID의 로컬 체크포인트를 사용하며, 서버 순공으로 타이머를 이어가는 동작은 이어하기 단계에서 연결해요.

복구하려던 UUID가 자동 종료된 경우 GET /api/sessions/{sessionId}/recovery-result로 이미 저장된 종료 결과를 조회해요. 계정 소유자에게만 회차, 제목, 시작·종료 시각, 종료 사유와 순공을 돌려줘요. 사용자 출관이나 활성 세션 등 자동 종료 결과가 없는 경우는 404 SESSION_NOT_FOUND예요.

### 7-3. `POST /api/sessions/{id}/events` — 상태 변화 기록

같은 계정과 입관한 기기에서 최대 50개 이벤트를 발생 순서대로 보내요. 빈 events 배열은 30초마다 보내는 하트비트예요.

```json
{
  "clientDeviceId": "e1e49d26-a015-4fb8-8e4e-3b099ea1b112",
  "events": [
    {
      "eventId": "6f1c2a9e-0d3b-4a7e-9c55-2b1f0e8d7a10",
      "type": "PAUSE",
      "source": "SYSTEM",
      "reason": "HIDDEN",
      "occurredAt": "2026-11-24T14:10:00+09:00"
    }
  ]
}
```

| 상황 | 응답 |
| --- | --- |
| 로그인하지 않음 | 401 UNAUTHENTICATED |
| 세션이 없거나 다른 계정의 세션 | 404 SESSION_NOT_FOUND |
| 같은 계정의 다른 기기 | 409 SESSION_ON_OTHER_DEVICE |
| 종료된 세션에 새 이벤트 또는 빈 묶음 전송 | 409 SESSION_ALREADY_ENDED |
| 이벤트 사유가 잘못됐거나 START 또는 END를 보냄 | 400 VALIDATION_FAILED |
| 새 이벤트가 역순이거나 서버 시각보다 1분 넘게 미래 | 400 INVALID_EVENT_TIME |

응답은 200과 현재 상태 currentState, 마지막 수신 시각 lastSeenAt이에요. 같은 eventId가 다시 오면 이미 저장된 행을 유지해요. 새 이벤트의 검증에 실패하면 묶음 전체를 취소해요. 서버가 세션 행을 잠근 뒤 순번을 배정하고 상태와 마지막 수신 시각을 한 트랜잭션에서 갱신해요.

2분 넘게 연락이 없으면 서버가 공백 시작점에 SYSTEM PAUSE와 CONNECTION_GAP 사유를 기록해요. START는 입관 API가 기록하고 END는 출관 API에서 기록해요.

### 7-4. `POST /api/sessions/{id}/end` — 출관

요청:
```json
{ "clientDeviceId": "0c9f905e-0718-414a-8b68-6b9940c8d9e1", "endedAt": "2026-11-24T14:39:12+09:00" }
```

서버 동작:
1. 로그인 계정이 소유한 세션을 잠그고 시작 기기를 확인해요. 시작 기기에서 이미 종료 또는 폐기된 세션을 재시도하면 저장 결과를 HTTP 200으로 반환해요.
2. 마지막 이벤트보다 앞서거나 서버 시계보다 1분 초과로 앞선 종료 시각은 거부해요. 2분 초과 연결 공백이 생기면 일시정지 경계를 기록하고 `END`를 한 번 저장해요.
3. 시작부터 종료까지 실제 경과가 1초 미만이면 `DISCARDED`로 저장하고 시간 합계는 0으로 반환해요. 1초 이상이면 4장 방식으로 순공과 상태별 시간을 계산해 `ENDED`로 저장해요. 두 경우 모두 활성 세션이 해제돼요.

응답 `200`:
```json
{ "id": "019abfb9-0000-7000-8000-123456789abc", "status": "ENDED",
  "startedAt": "2026-11-24T14:00:00+09:00", "endedAt": "2026-11-24T14:39:12+09:00",
  "endReason": "USER", "focusSeconds": 2232, "awaySeconds": 120, "unknownSeconds": 0, "pausedSeconds": 0, "awayCount": 1,
  "reward": {
    "sessionId": "019abfb9-0000-7000-8000-123456789abc", "status": "GRANTED",
    "amount": 37, "baseMinutes": 37, "multiplier": 1.00,
    "goalReached": false, "penalized": false, "reasonCode": null, "promotion": null
  }
}
```
- 수동 출관은 사용자 행부터 잠그고 결과를 확정한 뒤, 같은 트랜잭션에서 `SessionRewardService.settle(userId, sessionId)`를 호출해 응답의 `reward`에 넣어요. 재시도는 저장된 판정과 당시의 경지 상승 정보를 반환해요. `DISCARDED` 수련은 미지급 판정만 저장해요.

| 상황 | 상태 | code |
|---|---|---|
| 내 세션 아님 | 404 | `SESSION_NOT_FOUND` |
| 시작 기기와 요청 기기가 다름 | 409 | `SESSION_ON_OTHER_DEVICE` |
| endedAt이 마지막 이벤트보다 이전이거나 서버 시계보다 1분 초과 미래 | 400 | `INVALID_EVENT_TIME` |

#### `POST /api/sessions/{sessionId}/end-from-other-device` — 다른 기기에서 출관

같은 계정이 다른 기기에서 [그 수련 출관하기]를 선택할 때 쓰는 요청이에요. 활성 조회 오류 상세의 `sessionId`를 사용하고, 본문에는 **요청한 기기 UUID**인 `clientDeviceId`를 보내요. 종료 시각은 서버 현재 시각과 마지막 저장 이벤트 중 늦은 시각으로 정해요. 시작 기기에서 이 경로를 호출하면 400 `VALIDATION_FAILED`, 다른 계정의 세션이면 404 `SESSION_NOT_FOUND`예요. 같은 UUID를 다시 보내면 저장 결과를 200으로 반환해요.

#### `GET /api/sessions/{sessionId}/reward` — 출관 보상 조회

로그인한 사용자의 저장된 판정을 조회해요. 미로그인은 401, 타인의 수련이나 아직 정산되지 않은 수련은 404 `SESSION_REWARD_NOT_FOUND`를 반환해요.

| `data` 필드 | 의미 |
|---|---|
| `sessionId`, `status` | 수련 ID와 지급 상태(`GRANTED` 또는 `NOT_ELIGIBLE`) |
| `amount`, `baseMinutes`, `multiplier` | 지급 내공, 분 단위로 내림한 순공, 최종 배율 |
| `goalReached`, `penalized` | 폐관 목표 달성 여부와 집중률 패널티 여부. 둘 다 참이면 0.5배 패널티 문구를 표시해요. |
| `reasonCode` | 미지급 사유(`BELOW_MIN_FOCUS`, `BELOW_MIN_REWARD`, `SESSION_DISCARDED`). 지급 시 `null`. |
| `promotion` | 이 수련으로 상승한 경지의 `realm` 코드와 `realmName` 이름. 상승이 없으면 `null`. |

#### `POST /api/growth/rewards/preview` — 수련 결과로 출관 보상 미리보기

로그인 후 JSON으로 수련 결과와 판정 전 성장 상태를 입력해요. 수련·성장 기록 없이 실행할 수 있어요. 실제 정산과 같은 규칙을 적용하며, 결과를 확인해도 내공은 적립되지 않아요.

```json
{
  "kind": "SECLUSION",
  "focusSeconds": 3120,
  "targetSeconds": 3000,
  "focusRate": 82,
  "currentInnerPower": 950,
  "currentRealm": "SAMRYU"
}
```

이 예시의 응답은 `amount` 62, `multiplier` 1.20, `projectedInnerPower` 1012, `projectedRealm` `IRYU`, `promoted` true예요. 운기 조식은 `targetSeconds`를 생략하고, 폐관 수련은 순공이 1분 이상이면 `focusRate`를 넣어요. 잘못된 입력은 400 `VALIDATION_FAILED`를 반환해요.

### 7-5. `GET /api/sessions/{id}` — 결과 + 수련 일지

- 7-4 응답에 `"events": [ { "eventId", "type", "reason", "occurredAt" }, ... ]`를 더해서 줘요.
- 진행 중인 세션도 조회할 수 있어요 (PC06 ⑥ 수련 일지 패널). 이때 결과 필드는 `null`이에요.

## 8. 구현 순서

1. **공통 모델:** `SessionKind`, `SessionState`, `SessionStatus`, `EventType`, `EventReason`
2. **DB 연결:** `FocusSessionDao`와 `SessionEventDao`의 MyBatis XML 매퍼, `FocusSessionService`와 구현체
3. **`SessionTimeCalculator` + JUnit 테스트를 먼저 작성:** 4장의 예시 두 개를 그대로 테스트로 옮겨요
4. **start / active:** 입관과 진행 중 세션 조회를 구현했어요.
5. **events:** 7-3 검증 표를 한 줄씩 구현
6. **end:** 멱등 처리 포함
7. **detail**
8. **시나리오 재현:** Postman으로 9장 시나리오를 먼저 돌려 보고, 그다음 프론트·AI 파트와 실제 흐름을 맞춰요

> 로그인은 [01 명세](01-auth.md) 7-6의 **로컬 전용 `POST /api/dev/login`** 으로 해요. 소셜 로그인이 완성되기 전에도 이 명세를 개발할 수 있어요. "B 계정으로 A의 세션 접근" 같은 테스트는 서로 다른 테스트 무호로 로그인해 발급받은 두 세션으로 확인해요.

막히면 **"02 명세 5단계"** 처럼 단계 번호로 물어보세요.

## 9. 완료 체크 (기획서 완료 기준)

- [ ] **M01:** 60초 집중 → 30초 정지 → 30초 집중 → 종료하면 `focusSeconds` 90, 기록 한 건
- [ ] **M05:** 30초 넘게 자리를 비웠다 돌아오면 `awayCount` 1
- [ ] 카메라 권한을 거부하면 준비 화면에서 안내하고 입관을 막음
- [ ] 같은 eventId를 두 번 보내도 이벤트는 1건
- [ ] end를 두 번 불러도 같은 결과, 세션 1건
- [ ] 진행 중인데 새로 시작하면 409
- [ ] B 계정으로 A의 세션을 조회하거나 이벤트를 보내면 404
- [ ] 새로고침 후 `/active`로 타이머가 이어짐
- [ ] DB 어디에도 이미지·영상 데이터 없음

## 10. 나중에 (이번 범위 아님)

- **과목·계획 연결 (M03, M06):** start 요청에 `subjectId`, `planId` 추가
- **탭 이탈 (M09):** 화면이 숨겨지면 `PAUSE`와 사유 `HIDDEN`을 보내고 복귀 후 재개해요.
- **보상 지급 (M12):** 수동 출관과 자동 종료 모두 결과를 확정한 트랜잭션에서 같은 서버 정산 서비스를 호출해요.
- **자정을 넘는 세션의 일간 통계 분리:** M02 통계 명세에서
- **자동 종료 (`FC-TR-900-018`):** 매분 진행 중 세션을 검사해요. 일시정지 1시간 초과는 `state_changed_at` 및 `PAUSE_TIMEOUT`, 무응답 1시간 초과는 `last_seen_at` 및 `CONNECTION_LOST`로 종료해요. 두 조건이 충족되면 먼저 만료된 기준을 적용하고, 시각이 같으면 일시정지를 적용해요. 클라이언트의 시작 시각이 마지막 수신보다 늦은 예외에서는 시작 시각으로 폐기해요. 종료 이벤트 출처는 SYSTEM이에요. MySQL의 ShedLock으로 스케줄 실행을 조정하고, 수련을 잠근 뒤 만료 여부를 다시 확인해 수동 출관이나 재실행과 겹쳐도 한 번만 확정해요.
- **네트워크 끊김:** 즉시 일시정지하고, 마지막 수신 시각부터 2분을 넘긴 공백은 순공에서 제외해요.
