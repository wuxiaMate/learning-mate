# 합동 수련방 백엔드·프론트엔드 개발 계획

2026-12-11 · 기준 브랜치 `feat/kjh` · 기능명세서 v1.2 기반 제안

## 목표

로그인한 사용자가 연무장 문파 메뉴에서 방을 만들거나 찾고, 자기 자리에서 수련한 뒤 다시 돌아올 수 있게 한다. 같은 방의 멤버는 자리 상태와 공지를 함께 보며, 카메라를 선택하고 동의한 멤버끼리 영상을 공유한다. 수련 결과와 보상은 사용자별 기존 수련 흐름에서 처리한다.

개발 계획은 기능 ID 오름차순으로 읽는다. 첫 통합 확인은 두 계정이 비밀번호 방에 입장하고, 한 사람이 문파로 나간 뒤 멤버 자리를 유지한 채 재입장하는 흐름이다.

## 기능 ID 순 개발 계획

| 기능 ID | 기능 | 백엔드 | 프론트엔드 |
| --- | --- | --- | --- |
| `FC-RM-100-002` | 코드로 입장 | v1.2 삭제 | v1.2 삭제 |
| `FC-RM-100-014` | 방 목록·카테고리 | 공개 방 목록을 카테고리별로 조회하고 잠금 여부, 수련 중 인원, 정원, 내 멤버십을 반환 | 문파 목록을 API에 연결하고 마감·빈 목록·기존 멤버 바로 입장 처리 |
| `FC-RM-110-001` | 수련방 만들기 | 방·방장 멤버·선택한 고정 공지를 같은 트랜잭션으로 저장하고 비밀번호는 해시로 보관 | 방 설정 입력을 검증하고 저장 후 방장 입장 준비로 이동 |
| `FC-RM-120-003` | 내 자리 모습·영상 공유 동의 | 입장별 동의 시각을 기록하고 현재 입장에서 동의한 경우 송출 허용 | 영물을 기본으로 표시하고 카메라를 선택하거나 재입장하면 새 동의 확인 |
| `FC-RM-120-015` | 입장 준비 | 비밀번호·정원·닉네임을 확인한 뒤 멤버십과 입장을 저장 | 방장 규칙·공통 규칙·상태 메시지를 표시하고 오류에 따라 수정·재시도 제공 |
| `FC-RM-130-004` | 수련방 화면 | 자리와 방 요약을 조회하고 기존 개인 수련의 상태·오늘 순공 집계를 재사용 | 정원만큼 자리를 배치하고 방 목표·멤버 상태·개인 폐관 수련 시작을 연결 |
| `FC-RM-130-006` | 방장 넘기기 | 현재 방장과 위임할 활성 멤버를 검증하고 방장 변경 기록 | 방장에게 멤버 선택과 위임 동작 제공 |
| `FC-RM-130-007` | 방장 강제 퇴장 시 위임 | v1.2 삭제 | v1.2 삭제 |
| `FC-RM-130-008` | 나가기·그만두기·닫힘 | 나가기는 입장만 종료하고, 그만두기는 멤버십을 종료하며 마지막 멤버가 그만두면 방 닫기 | 나가기와 그만두기를 별도 동작으로 표시하고 닫힌 방에서 목록으로 복귀 |
| `FC-RM-130-010` | 영상 연결 | 인증된 같은 방의 카메라 참여자끼리 WebSocket 시그널링 전달 | WebRTC 영상 연결·해제와 카메라 권한 거부 처리 |
| `FC-RM-130-011` | 참여자 끊김·재접속 | 2분 내 같은 입장 복구, 만료 시 해당 입장 종료, 재접속 기록 | 끊김·재연결·오프라인 표시와 복구 후 최신 방 정보 반영 |
| `FC-RM-130-012` | 방 활동 목록 | 방 활동의 권한 확인과 페이지 조회 | 입장·퇴장·설정 변경·공지 등 활동을 시간순으로 표시 |
| `FC-RM-130-013` | 수련방 설정 변경 | 방장 권한·버전·활성 멤버 수를 확인하고 방 설정 저장 | 방장 설정 폼과 정원 축소·동시 수정 오류 안내 |
| `FC-RM-130-016` | 내 자리 설정 | 닉네임·상태 메시지·자리 모습을 수정하고 변경 알림 | 입장 준비 폼을 재사용하고 비밀번호 입력 없이 저장 결과를 자리 화면에 반영 |
| `FC-RM-140-005` | 초대 코드 | v1.2 삭제 | v1.2 삭제 |
| `FC-RM-150-017` | 방 소개와 공지 보기 | 방 소개와 공지·답변 조회. 공지는 고정 우선·최신순 | 수련방의 공지 바에서 소개와 공지 화면 열기 |
| `FC-RM-150-018` | 공지 작성 | 방장 공지 작성·고정·해제·숨김 삭제와 등록 활동 기록 | 방장에게만 공지 작성·관리 동작 제공 |
| `FC-RM-150-019` | 공지 답변 | 공백 답변 차단, 작성자·방장 권한 확인 후 숨김 삭제 | 공지별 답변 입력·시간순 표시·권한에 맞는 삭제 동작 |
| `FC-RM-900-009` | 방 활동 로그 | 정의된 활동 저장과 새벽 90일 초과 로그 정리 | 활동 목록은 `FC-RM-130-012`에서 연결 |
| `FC-RM-900-020` | 방장 미접속 위임 | 매일 새벽 30일 초과 미접속 방장을 최근 30일 내 입장한 멤버에게 위임 | 갱신된 방장과 방 활동 표시 |
| `FC-SE-110-012` | 회원 탈퇴 시 방 나가기 | 모든 방에서 입장·멤버십 종료, 남은 멤버에게 위임하거나 빈 방 닫기 | 기존 회원 탈퇴 흐름에서 수련방 접속과 화면 상태 정리 |

방 목록은 방 생성 전에 테스트 데이터로 확인할 수 있다. 영상 동의는 `FC-RM-120-003`에서 계약을 정하고 `FC-RM-120-015`의 입장으로 저장한 뒤 `FC-RM-130-010`의 송출에서 검증한다. 방 활동 조회는 기록 데이터를 준비해 검증하고, 90일 보관 정책은 `FC-RM-900-009`에서 완성한다.

## 사용자 흐름

```mermaid
flowchart LR
    A["문파 목록"] --> B["방 만들기 또는 입장 준비"]
    B --> C["멤버·입장 기록"]
    A -->|"기존 멤버"| C
    C --> D["수련방 자리"]
    D --> E["기존 폐관 수련과 개인 수련록"]
    D --> F["방 소개·공지·활동"]
    D -->|"문파로 나가기"| A
    D -->|"방 그만두기"| G["멤버 자리 해제"]
```

## 자료 대조

| 자료 | 개발에 적용할 내용 |
| --- | --- |
| [기능명세서 v1.2](../../docs/project%20plan/LearningMate_기능명세서_v1.2.xlsx) | `기능명세서_합동 수련방` A5:P25를 기준으로 적용 기능 18개와 삭제 3개를 확인했다. 화면과 요구사항 ID는 `화면 목록` 34~39행, `요구사항 목록` 41~45행을 대조했다. |
| [추가 기능 제안서](../../docs/project%20plan/WuxiaMate_추가기능_제안서.pptx) | 6번 슬라이드에 얼굴 노출 부담을 줄이는 영물 자리, 영상 동의, 방 공지와 답변이 있다. 영물을 카메라 권한 없이 입장할 수 있는 기본 경로로 둔다. |
| [와이어프레임 v0.5](../../Wireframe/v0.5/15-문파-그룹-스터디) | 01~07 화면을 사용한다. [자리 배치 시안](../../Wireframe/v0.5/15-문파-그룹-스터디/05-합동-수련방-자리-배치.webp)의 공지 바, 상태별 자리, 순공, 목표 달성 표시를 기존 패널에 적용한다. |
| [ERD v0.7](../../docs/backend/00-erd.md#4-6-문파-합동-수련방) · [DDL 초안](../../docs/backend/sql/V5__additional_features.draft.sql) | 방·멤버십·입장 기록의 분리, 여러 방의 멤버십과 동시 접속 한 방, 방 단위 정원 잠금, 종료 수련 기반 오늘 순공을 설계 기준으로 삼는다. |
| [유스케이스](../../docs/project%20plan/LearningMate_유스케이스.html) · [프로젝트 README](../../README.md) | 유스케이스의 정원 6명·초대 코드·2분 방장 위임과 README 일부 예전 흐름은 v1.2와 불일치한다. v1.2의 정원 30명, 공개 목록, 30일 미접속 위임을 적용한다. |

### 현재 코드에서 이어갈 부분

- **백엔드**는 Spring Boot·Java 21·MyBatis·MySQL 8.4·Flyway 구조다. 실제 [V1 초기 스키마](../../backend/src/main/resources/db/migration/V1__init.sql)에 방과 초대 코드 테이블이 있지만 방 API와 WebSocket 설정은 아직 없다. 마이그레이션 디렉터리는 [V8](../../backend/src/main/resources/db/migration/V8__session_pushed_plan_count.sql)까지 사용 중이다. 다음 빈 버전의 방 전용 마이그레이션을 작성한다. 작성 시점 후보는 V9다.
- **프론트엔드**는 Vue·Pinia 기반이다. [ScrollPanel](../../frontend/src/components/yard/ScrollPanel.vue)에 방 목록·만들기·준비·수련방·공지 화면이 연결돼 있다. [rooms 스토어](../../frontend/src/stores/rooms.js)의 예시 방·평문 비밀번호 비교·가짜 인원과 순공을 실제 API 결과로 교체한다. [RoomSeatAvatar](../../frontend/src/components/panels/RoomSeatAvatar.vue)의 영상 자리도 실제 영상과 연결 전·실패 상태를 지원하게 한다.
- **개인 수련**은 [FocusSessionController](../../backend/src/main/java/com/wuxiamate/focus/controller/FocusSessionController.java)와 [training 스토어](../../frontend/src/stores/training.js)를 재사용한다. 합동방 입장 자체로 수련을 시작하지 않는다. [회원 탈퇴](../../backend/src/main/java/com/wuxiamate/user/service/UserServiceImpl.java)와 [30일 후 계정 정리](../../backend/src/main/java/com/wuxiamate/user/service/AccountPurgeServiceImpl.java)에 방 데이터 처리가 필요하다.

## 데이터와 상태

| 데이터 | 역할과 불변 조건 |
| --- | --- |
| `study_rooms` | 카테고리, 목표, 정원, 소개, 닉네임 규칙, 방장, 상태, 버전. 비밀번호는 숫자 4~8자리 문자열로 검증해 맨 앞의 0을 보존하고 BCrypt 해시만 저장한다. 공개 목록에는 잠금 여부를 반환한다. |
| `room_members` | 활성 멤버만 정원을 차지한다. 사용자와 방의 조합, 방 내 대소문자 무시 닉네임을 각각 유일하게 유지한다. 방장은 열린 방의 활성 멤버다. 그만두면 닉네임이 풀리고 재가입 시 새 멤버십이 생긴다. |
| `room_participations` | 사용자당 활성 입장 한 건. 입장과 종료 시각, 종료 사유, 현재 입장의 동의 시각을 기록한다. 멤버십과 달리 나가기·접속 만료로 끝난다. 재시도가 참여 횟수를 늘리지 않도록 기존 활성 입장을 반환한다. |
| `room_notices`, `room_notice_replies`, `room_activity_logs` | 공지·답변은 숨김 삭제, 활동 로그는 90일 보관. 공지에는 작성 당시 멤버 관계를 보존하고 탈퇴 후 계정 정리 시 표시 이름과 개인 식별 참조의 처리를 검증한다. |
| WebSocket 메모리 | 인증된 접속, 마지막 응답, 재접속 유예, 현재 공유 상태와 시그널링을 관리한다. 방에 보이는 수련 상태는 기존 수련 서버의 상태를 사용한다. 포커스 세션과 영상 연결의 생명주기를 독립적으로 관리한다. |

- 생성·최초 입장·설정 변경·방장 위임·그만두기의 DB 변경과 활동 로그는 같은 트랜잭션에서 처리한다. 입장·정원 변경·방장 변경·탈퇴 정리는 정해진 잠금 순서로 직렬화한다. 사용자 잠금을 쓰는 작업은 사용자부터 잠그고, 여러 방은 ID 순으로 잠근다. 대기 후 현재 멤버 수와 권한을 다시 검사한다. 커밋 뒤에 화면 갱신 신호를 보낸다.
- 나가기는 현재 입장만 종료한다. 방 그만두기는 입장과 멤버십을 정리한다. 방장은 활성 멤버에게 위임한 뒤 그만둘 수 있고, 혼자면 방을 닫는다. 방장 탈퇴는 남은 멤버 중 무작위 위임을 적용한다. 매일 새벽 장기 미접속 위임은 별도로 실행하며 방장과 후보의 마지막 입장 시점을 잠금 안에서 재확인한다.
- 오늘 순공은 ERD 기준으로 방 밖 수련을 포함한 종료 수련의 확정 집중 구간을 합산한다. 기존 [통계 서비스](../../backend/src/main/java/com/wuxiamate/statistics/service/FocusStatisticsService.java)와 같은 한국 자정 경계를 사용하고 방 멤버를 일괄 조회한다. 진행 상태와 확정 순공을 각각 제공한다. 비접속 멤버는 오프라인에 두고, 접속 중 수련 중 → 자리 비움 → 오늘 아직 순으로 정렬한다. 같은 상태에서는 순공 내림차순, 동점에서는 멤버 ID로 고정한다.

## API와 화면 연결 초안

경로는 모두 `/api/rooms` 기준이다. 기존 로그인 세션과 `ApiResponse`를 재사용한다. 실제 경로와 DTO 명은 착수 시점의 구현 계약으로 확정한다.

| 동작 | HTTP 제안 | 프론트 진입점과 계약 |
| --- | --- | --- |
| 목록·생성 | `GET /` · `POST /` | `TogetherPanel.vue`, `TogetherCreatePanel.vue`. 목록은 카테고리·총 방 수·정원·멤버 수·수련 중 수·잠금 여부·내 멤버십을 반환한다. 생성은 입력값과 재시도 키를 받아 방·방장 멤버·선택한 고정 공지를 함께 저장하고 입장 준비로 간다. |
| 입장 준비·수련방 | `GET /{id}/entry` · `POST /{id}/participations` · `GET /{id}` | `TogetherJoinPanel.vue`, `TogetherRoomPanel.vue`. 준비 정보는 새 참가자에게도 제공한다. 입장 요청은 방 닉네임·상태 메시지·`displayMode`·`petLook`·이번 동의 여부를 받는다. 비밀번호는 신규 멤버에게만 요구한다. 방 본문과 자리는 멤버 권한을 확인하고 입장 이후 반환한다. |
| 자리·나가기·그만두기 | `PATCH /{id}/members/me` · `DELETE /{id}/participations/me` · `DELETE /{id}/members/me` | 내 자리 변경은 멤버 `version`을 확인한다. 동의 없이 카메라 송출을 켤 수 없다. ‘나가기’와 ‘그만두기’를 별도 요청으로 연결하고 재요청 시 같은 종료 처리를 반복하지 않는다. |
| 방 설정·위임 | `PATCH /{id}` · `PUT /{id}/host` | `TogetherRoomPanel.vue`에서 방장 메뉴를 연다. 방 `version`을 확인하고, 비밀번호 필드는 유지·해제·변경을 구분한다. 방장 위임 대상은 현재 활성 멤버 ID를 받는다. |
| 공지·답변·활동 | `GET/POST /{id}/notices` · `PATCH/DELETE /{id}/notices/{noticeId}` · `POST /{id}/notices/{noticeId}/replies` · `DELETE /{id}/notices/{noticeId}/replies/{replyId}` · `GET /{id}/activities` | `TogetherNoticePanel.vue`와 수련방 활동 영역. 방장이 공지 작성·고정·숨김 삭제를 하고, 답변 삭제는 작성자나 현재 방장으로 제한한다. 공지와 답변의 소속 방을 함께 검증한다. |
| 실시간·영상 | `/ws/rooms` | 세션 쿠키와 Origin을 확인하고 해당 입장에 연결한다. 접속·자리·공지 변경 알림과 같은 방 카메라 멤버 간 offer·answer·ICE 교환을 처리한다. 재접속 시 HTTP 또는 소켓 스냅숏으로 화면을 다시 맞춘다. |

확정 오류는 `403 ROOM_PASSWORD_MISMATCH`, `409 ROOM_NICKNAME_TAKEN`, `409 ROOM_FULL`이다. 멤버 외의 방 본문 접근은 404, 닫힘 경쟁은 `409 ROOM_CLOSED`, 다른 방 접속 중은 `409 ROOM_ALREADY_PRESENT`, 오래된 버전은 `409 CONCURRENT_MODIFICATION`을 제안한다. 기존 `api/errors.js`에서 코드별 안내를 표시한다. 목록의 인원과 별개로 입장 트랜잭션에서 정원을 재검사한다. 비밀번호는 ERD에 따라 한 방에서 연속 5회 실패하면 1분간 제한하고, 제한 범위는 사용자와 방의 조합으로 둔다. 응답이나 로그에서 원문을 노출하지 않는다.

## 공통 작업과 통합 검증 기준

### 계약 확정과 영상 실측 준비

- [ ] 명세서·ERD에서 빠진 아래 제품 결정을 기록하고, 목록·방 스냅숏·입장·오류 응답을 예시 JSON으로 교환한다.
- [ ] 구현 착수 시 별도 환경에서 HTTPS·WSS 경로를 확인하고, 다른 네트워크의 브라우저 두 대로 영상 연결을 실측한다. 공개 STUN의 연결 실패 사례와 TURN 사용 시 연결 복구 여부를 기록하고 이후 카메라 동시 연결 검증을 준비한다.

### 방과 멤버십의 두 계정 통합

- [ ] 실제 V1~V8에서 room 테이블의 행 존재 여부를 대상 DB별로 읽기 전용 확인한다. 초안의 `member_id NOT NULL`과 `room_invites` 삭제 전제를 확인한다. 기존 행이 있으면 멤버십 역채움과 초대 관련 로그의 보존·변환 규칙을 정한 뒤 제약을 적용한다. 빈 MySQL 설치와 기존 스키마 업그레이드를 각각 검증한다.
- [ ] `backend/src/main/java/com/wuxiamate/room/`에 컨트롤러·서비스·DAO·DTO를 두고, `backend/src/main/resources/mapper/RoomDao.xml` 등 방 매퍼를 작성한다. 목록·생성·준비·입장·내 자리·나가기·방 상세와 공통 오류를 연결한다. 계정 삭제와 충돌할 외래 키 정리 전략을 정하고 방 운영·공지·회원 탈퇴의 통합 검증에서 확인한다.
- [ ] `frontend/src/api/rooms.js`를 만들고 기존 rooms 스토어와 `TogetherPanel`·`TogetherCreatePanel`·`TogetherJoinPanel`·`TogetherRoomPanel`을 연결한다. 빈 목록·로딩·실패 안내, 잘못된 값 수정 후 재시도, 정원 마감과 기존 멤버 경로를 확인한다.
- [ ] **완료 기준**은 두 계정이 실제 API와 MySQL로 같은 방을 보고, 비밀번호 입장·나가기·재입장 후 새로고침해도 같은 멤버 자리와 공지가 보이는 것이다. 마지막 한 자리 동시 입장은 한 건만 성공한다.

### 방 운영·공지·회원 탈퇴

- [ ] 방장 설정·수동 위임·그만두기·닫힘을 추가한다. 방장·일반 멤버 UI를 연결하고, 방장 위임과 정원 축소가 입장/탈퇴와 경합할 때 일관성을 확인한다.
- [ ] 공지 고정·해제·숨김 삭제와 답변을 추가한다. 최초 공지를 고정하고, 고정 공지가 없으면 방 소개 한 줄을 공지 바에 보여 준다. 목록은 고정 먼저·최신순, 답변은 시간순으로 표시한다.
- [ ] 회원 탈퇴 트랜잭션에서 모든 방의 참여·멤버십을 종료하고 방장 위임 또는 닫힘을 처리한다. 계정 복구 후 기존 방 멤버십 복원은 별도 제품 정책이 필요하다. 30일 경과 정리 경로에 남는 FK는 의존 순서대로 정리한다. 유지하는 공지·답변·활동을 익명화하고 시험 데이터로 다른 멤버의 방 기록이 보존되는지 검증한다.
- [ ] 기존 스케줄러·ShedLock 패턴으로 매일 새벽 장기 미접속 위임과 90일 초과 로그 삭제를 구현한다. 방장의 마지막 입장이 30일 경계보다 이전이고, 같은 경계 이후 입장한 활성 멤버가 있을 때 위임한다. 활동 조회는 페이지 단위로 제공한다.
- [ ] **완료 기준**은 비멤버와 일반 멤버의 방장 기능 호출이 차단되고, 여러 방에 가입한 방장의 탈퇴와 완전 삭제가 끝나며, 남은 멤버의 방과 공지가 유지되는 것이다.

### 접속·재접속과 개인 수련 상태

- [ ] 세션 인증과 입장 권한을 검증하는 Spring WebSocket 핸들러, 만료 처리, 프론트의 소켓 생명주기를 연결한다. 목록 접근과 접속 종료를 분리한다. 방 안 공지·자리 편집·개인 수련 준비/진행 화면 이동 중에는 같은 입장을 유지한다. 명시적 나가기·그만두기·로그아웃 때 해당 접속을 정리한다.
- [ ] 새 접속마다 세대 식별자를 부여한다. 연결이 끊기면 즉시 표시하고, 2분 안에 같은 유효 입장이 복구되면 같은 참여 ID로 복귀한다. 만료 시 해당 참여 한 건만 `DISCONNECTED`로 종료한다. 멤버와 방장은 유지한다. 만료 후에는 기존 멤버 재입장으로 새 참여 ID를 만든다. 끊김 뒤 복구가 성공하면 만료 전후 모두 `RECONNECTED` 활동을 한 번 기록한다. 최근 연결을 이전 탭의 종료 처리나 만료 작업이 닫을 수 없게 한다.
- [ ] 서버 재시작 후 메모리에 없는 활성 입장을 정리하는 규칙을 구현한다. 단일 노드 검증 환경에서 옛 입장과 재입장의 충돌을 재현한다. 다중 인스턴스 배포라면 공유 접속 상태와 인스턴스 간 이벤트 전달 방식을 먼저 확정한다.
- [ ] 기존 수련 상태에서 `FOCUS`는 수련 중, `AWAY`·`PAUSED`·`UNKNOWN`은 자리 비움으로 매핑하는 안을 검증한다. 입장 자체는 수련 상태를 바꾸지 않는다. 개인 수련 시작·정지·이탈·출관 이후 방 자리를 갱신하고, 한국 자정을 넘긴 수련의 확정 순공과 방 목표 달성 수를 확인한다.
- [ ] **완료 기준**은 서로 다른 브라우저에서 자리 변경이 반영되고, 끊김 유예 전후와 새로고침 후 정원·활동·순공이 실제 서버 데이터와 일치하는 것이다. 방 접속을 종료해도 기존 개인 수련의 정산이 정상적으로 완료돼야 한다.

### 동의 기반 영상과 인수 검증

- [ ] 카메라 선택과 브라우저 권한, 현재 입장에서의 사용자 동의를 모두 확인하고, 같은 방의 유효한 카메라 참여자끼리 WebRTC를 연결한다. 영물에는 시그널링을 보내지 않는다. 서버에 동의·켜고 끈 기록을 남기고 영상이나 SDP·ICE 본문은 저장하지 않는다. 영상 전송은 앱 서버 밖에서 처리한다.
- [ ] 영물로 전환하거나 나가면 송출과 연결을 닫는다. 다른 탭, 폐관 수련 AI 측정, 방 영상이 카메라 스트림을 공유할 때 소유권을 구분한다. 방 영상 종료가 진행 중인 개인 측정을 끊거나, 개인 측정만 켠 영상이 방에 공개되는 경우를 테스트한다.
- [ ] 공용 STUN·TURN 사용 여부를 시연 전에 결정한다. TURN이 필요한 경우 미디어를 중계하므로 허용 여부와 로그·저장 정책을 확정한다. 실제 브라우저로 카메라 2명과 영물 멤버가 섞인 방, 권한 거절, Wi-Fi와 모바일망 간 연결, 재연결, 30인 상태 동기화를 각각 검증한다. 30명이 모두 카메라를 켜는 P2P 메시에는 435개의 피어 연결이 생기므로, 카메라 수를 2·4·8명에서 늘려 CPU·업로드·연결 실패·복구 시간을 측정한다. [WebRTC 연결 가이드](https://webrtc.org/getting-started/peer-connections) · [MDN 카메라 권한](https://developer.mozilla.org/en-US/docs/Web/API/MediaDevices/getUserMedia)
- [ ] **완료 기준**은 재입장 직후 과거 동의로 송출이 자동 재개되지 않고, 누가 왜 영물 또는 연결 실패 상태인지 화면에서 확인할 수 있는 것이다. 영상 검증에서 합의한 동시 카메라 목표에 미달하면 인원 제약이나 SFU 도입을 제품 결정으로 올린다.

## 착수 시 확정할 제품 결정

| 결정 | 계획에 사용한 제안 |
| --- | --- |
| 기존 멤버 즉시 입장과 매회 영상 동의 | 비밀번호·닉네임 입력 없이 바로 입장하되 이번 입장의 영상은 기본 꺼짐으로 시작한다. 직전 모습이 카메라면 방 안에서 한 번 더 동의를 받고 켠다. 2분 내 자동 복구는 같은 입장으로 처리한다. 브라우저 새로고침으로 권한이나 송출 상태를 잃으면 카메라가 자동으로 켜지지 않게 한다. |
| 여러 방 멤버십과 방 전환 | 여러 방 가입을 허용한다. 다른 방 접속 상태에서 이동할 때 기존 방에서 나가는 동작을 화면에 표시하고, 서버는 동시 입장을 거부한다. 새 방 권한·정원 검증이 실패했을 때 원래 입장을 자동 종료하지 않는 경로를 제공한다. |
| 30명 정원과 영상 최대 동시 인원 | 정원 30명은 그대로 검증한다. 명세 경로인 P2P로 시작해서 영상 동시 인원을 실측하고, 다른 네트워크에서 TURN이 필요한지 결정한다. SFU는 합의된 규모가 P2P 측정치를 넘어설 때 검토한다. |
| 닉네임 규칙과 퀘스트 | 서버에서 공통 금지 기준을 검증하고 방장 규칙은 안내한다. 금지어 목록의 담당과 범위를 착수 시 정한다. 퀘스트의 근거는 `room_participations`에 남긴다. `FC-QT-100-004`의 ‘입장’ 기준과 ‘수련이 끝난 날’ 기준이 만나는 지점은 퀘스트 담당과 확정한다. 2분 내 재접속은 같은 입장으로 계산한다. |
| 탈퇴·복구 시 작성자 | 복구는 계정과 개인 수련 기록의 기존 규칙을 따르며, 방 멤버십은 새 입장으로 시작하는 안이다. 계정 완전 삭제 후 유지할 방 공지·답변은 작성자 익명화 방식과 함께 확정한다. |
| 카테고리와 활동 노출 | 시트 만들기 행의 ‘NCS·취업’을 목록·와이어프레임·ERD의 공통 분류 `NCS_JOB` 한 개로 적용한다. 활동 목록의 사용자용 이벤트는 FC-RM-130-012를 따르고, 끊김·재접속은 영속 로그와 필요한 연결 상태 안내에 사용한다. |

## 명세 추적

| 요구사항 | 적용할 기능 ID |
| --- | --- |
| RQ-RM-001 방 찾기·입장 | FC-RM-100-014, FC-RM-110-001, FC-RM-120-003, FC-RM-120-015 |
| RQ-RM-002 방장·방 운영 | FC-RM-130-006, FC-RM-130-008, FC-RM-130-013, FC-RM-900-020, FC-SE-110-012 |
| RQ-RM-003 방 기록 | FC-RM-130-012, FC-RM-900-009 |
| RQ-RM-004 실시간 연결 | FC-RM-130-004, FC-RM-130-010, FC-RM-130-011, FC-RM-130-016 |
| RQ-RM-005 공지와 답변 | FC-RM-150-017, FC-RM-150-018, FC-RM-150-019 |
| v1.2 삭제 | FC-RM-100-002, FC-RM-130-007, FC-RM-140-005 |

입력 검증은 명세서 값으로 고정한다. 방 이름 1~40자, 목표 1~16시간, 정원 2~30명과 기본 12명, 소개 최대 200자, 방장 닉네임 규칙 최대 60자, 방 닉네임 2~12자, 상태 메시지 최대 30자, 공지 최대 300자, 답변 최대 200자다. 공백만 있는 이름·공지·답변은 유효한 내용으로 처리하지 않는다.

## 검증 계획

| 확인 | 실행 방법 | 통과 기준 |
| --- | --- | --- |
| 백엔드 통합 | `backend`에서 전용 MySQL 8.4로 `.\mvnw.cmd clean verify`. 기존 스키마 테스트의 `room_invites` 목록과 새 테이블 목록을 수정한다. | 빈 DB와 기존 구조 업그레이드가 성공한다. 30번째 자리 동시 입장, 닉네임 대소문자 중복, 생성·입장 응답 유실 후 재시도, 비밀번호 변경 후 기존 멤버 입장을 검증한다. |
| 운영과 계정 | 고정 시계, 실제 MySQL, 방장과 멤버 테스트 계정으로 실행한다. | 30일 경계와 후보 없음, 마지막 멤버 방 닫힘, 계정 복구·완전 삭제, 활동 로그 90일 직전·직후, 공지 숨김과 권한 변경이 검증된다. |
| 프론트 회귀 | `frontend`에서 `npm run test:unit` 및 `npm run test:e2e -- e2e/rooms.spec.js` | 계약 테스트는 401·403·409·오프라인·권한 거부와 응답 도착 순서 역전을 확인한다. 예시 데이터 검증을 API 계약 기반으로 갱신한다. |
| 두 계정 실제 통합 | 실제 서버·MySQL에 브라우저 컨텍스트 두 개를 붙인다. 119초·120초 경계는 고정 시계 테스트에서 검증하고 브라우저는 실제 재연결과 화면을 확인한다. | 두 사용자가 방을 함께 쓰고, 나가기·그만두기·방 닫힘이 각각 맞게 진행된다. 다른 방 소켓 메시지가 전달되지 않고 영상 공유를 끄면 상대 화면에서도 송출이 끝난다. |
| 순공·영상 인수 | 한국 자정 경계 데이터, 30인 자리 스냅숏, 다른 네트워크와 실제 카메라를 사용한다. | 확정 순공·목표 달성 수가 기존 통계와 일치한다. 30명 입장, 카메라와 영물 혼합, 영상 동의 철회, 개인 수련 정산과 영상 전환을 각각 통과한다. |

실제 서비스 공개 기준은 적용 기능 18개와 주요 예외 검증 완료다. 중간 시연은 영물 자리의 방 만들기·참가·공지·나가기 흐름으로 진행할 수 있다. 실시간 상태와 영상 연결은 브라우저 두 개와 서로 다른 네트워크에서 확인한다.

## 기능 ID별 구현 기록

| 기능 ID | 변경 파일 | 검증 |
| --- | --- | --- |
| `FC-RM-100-002` | [rooms.js](FC-RM-100-002/rooms.js.md) · [setup-rooms.spec.js](FC-RM-100-002/setup-rooms.spec.js.md) | 제거 전 생성 결과의 `code`로 회귀 테스트 실패. 제거 후 전체 Vitest 100건, 방 화면 Playwright 6건은 기존 개발 서버에서 실행됐고, 작업 브랜치 브라우저 회귀는 다음 행에서 다시 확인. |
| `FC-RM-100-014` | [V9__room_directory.sql](FC-RM-100-014/V9__room_directory.sql.md) · [RoomCategory.java](FC-RM-100-014/RoomCategory.java.md) · [RoomDao.java](FC-RM-100-014/RoomDao.java.md) · [RoomSummary.java](FC-RM-100-014/RoomSummary.java.md) · [RoomController.java](FC-RM-100-014/RoomController.java.md) · [RoomDao.xml](FC-RM-100-014/RoomDao.xml.md) · [RoomApiTest.java](FC-RM-100-014/RoomApiTest.java.md) · [방 목록 API rooms.js](FC-RM-100-014/rooms-api.js.md) · [TogetherPanel.vue](FC-RM-100-014/TogetherPanel.vue.md) · [TogetherJoinPanel.vue](FC-RM-100-014/TogetherJoinPanel.vue.md) · [방 스토어 rooms.js](FC-RM-100-014/rooms.js.md) · [rooms.spec.js](FC-RM-100-014/rooms.spec.js.md) | API 연결 전 로그인 요청 404와 브라우저 빈 목록 실패를 확인. 전용 MySQL에서 V8→V9 적용과 스키마·목록 테스트 4건, 백엔드 전체 131건, Vitest 100건, 작업 브랜치 Vite에서 방 화면 Playwright 7건 통과. 서버 방 입장 저장은 FC-RM-120-015에서 연결한다. |
| `FC-RM-110-001` | [pom.xml](FC-RM-110-001/pom.xml.md) · [V10__room_creation.sql](FC-RM-110-001/V10__room_creation.sql.md) · [RoomCreateRequest.java](FC-RM-110-001/RoomCreateRequest.java.md) · [RoomService.java](FC-RM-110-001/RoomService.java.md) · [RoomController.java](FC-RM-110-001/RoomController.java.md) · [RoomDao.java](FC-RM-110-001/RoomDao.java.md) · [RoomDao.xml](FC-RM-110-001/RoomDao.xml.md) · [RoomApiTest.java](FC-RM-110-001/RoomApiTest.java.md) · [rooms-api.js](FC-RM-110-001/rooms-api.js.md) · [TogetherCreatePanel.vue](FC-RM-110-001/TogetherCreatePanel.vue.md) · [rooms-store.js](FC-RM-110-001/rooms-store.js.md) · [setup-rooms.spec.js](FC-RM-110-001/setup-rooms.spec.js.md) · [rooms.spec.js](FC-RM-110-001/rooms.spec.js.md) | 생성 전에 POST 405와 브라우저 요청 누락으로 실패. V9→V10 적용, 백엔드 검증 132건, Vitest 100건, 작업 브랜치 방 화면 Playwright 7건, Vite 빌드 통과. |
| `FC-RM-120-003` | [RoomSeatChoice.java](FC-RM-120-003/RoomSeatChoice.java.md) · [ErrorCode.java](FC-RM-120-003/ErrorCode.java.md) · [RoomSeatChoiceTest.java](FC-RM-120-003/RoomSeatChoiceTest.java.md) · [errors.js](FC-RM-120-003/errors.js.md) · [TogetherJoinPanel.vue](FC-RM-120-003/TogetherJoinPanel.vue.md) · [TogetherPanel.vue](FC-RM-120-003/TogetherPanel.vue.md) · [rooms.js](FC-RM-120-003/rooms.js.md) · [rooms.spec.js](FC-RM-120-003/rooms.spec.js.md) | 이전 카메라 선택이 다음 방에 남는 브라우저 오류를 재현했다. 수정 후 백엔드 134건, Vitest 100건, 작업 브랜치 방 화면 Playwright 7건 통과. 동의 시각의 DB 저장은 FC-RM-120-015에서 연결한다. |
| `FC-RM-120-015` | [V11__room_entry.sql](FC-RM-120-015/V11__room_entry.sql.md) · [RoomJoinRequest.java](FC-RM-120-015/RoomJoinRequest.java.md) · [RoomEntry.java](FC-RM-120-015/RoomEntry.java.md) · [RoomAdmission.java](FC-RM-120-015/RoomAdmission.java.md) · [RoomController.java](FC-RM-120-015/RoomController.java.md) · [RoomDao.java](FC-RM-120-015/RoomDao.java.md) · [RoomDao.xml](FC-RM-120-015/RoomDao.xml.md) · [ErrorCode.java](FC-RM-120-015/ErrorCode.java.md) · [RoomApiTest.java](FC-RM-120-015/RoomApiTest.java.md) · [rooms-api.js](FC-RM-120-015/rooms-api.js.md) · [errors.js](FC-RM-120-015/errors.js.md) · [rooms-store.js](FC-RM-120-015/rooms-store.js.md) · [TogetherJoinPanel.vue](FC-RM-120-015/TogetherJoinPanel.vue.md) · [TogetherPanel.vue](FC-RM-120-015/TogetherPanel.vue.md) · [rooms.spec.js](FC-RM-120-015/rooms.spec.js.md) | V10→V11 적용. 실제 MySQL에서 비밀번호·동의·같은 입장 재시도·마지막 자리 동시 요청을 검증했다. 백엔드 136건, Vitest 100건, 작업 브랜치 방 화면 Playwright 8건 통과. |
| `FC-RM-130-004` | [RoomSnapshot.java](FC-RM-130-004/RoomSnapshot.java.md) · [RoomSnapshotService.java](FC-RM-130-004/RoomSnapshotService.java.md) · [RoomController.java](FC-RM-130-004/RoomController.java.md) · [RoomDao.java](FC-RM-130-004/RoomDao.java.md) · [RoomDao.xml](FC-RM-130-004/RoomDao.xml.md) · [RoomApiTest.java](FC-RM-130-004/RoomApiTest.java.md) · [rooms-api.js](FC-RM-130-004/rooms-api.js.md) · [rooms-store.js](FC-RM-130-004/rooms-store.js.md) · [TogetherRoomPanel.vue](FC-RM-130-004/TogetherRoomPanel.vue.md) · [rooms.spec.js](FC-RM-130-004/rooms.spec.js.md) | 상세 API와 자리 표시를 추가하기 전 404와 공지 미표시를 재현했다. 권한 검증과 한국 자정 전후 순공 절삭을 테스트했고 백엔드 137건, Vitest 100건, 작업 브랜치 방 화면 Playwright 8건이 통과했다. |
| `FC-RM-130-006` | [RoomAdministration.java](FC-RM-130-006/RoomAdministration.java.md) · [RoomController.java](FC-RM-130-006/RoomController.java.md) · [RoomDao.java](FC-RM-130-006/RoomDao.java.md) · [RoomDao.xml](FC-RM-130-006/RoomDao.xml.md) · [RoomSnapshot.java](FC-RM-130-006/RoomSnapshot.java.md) · [RoomSnapshotService.java](FC-RM-130-006/RoomSnapshotService.java.md) · [ErrorCode.java](FC-RM-130-006/ErrorCode.java.md) · [RoomApiTest.java](FC-RM-130-006/RoomApiTest.java.md) · [rooms-api.js](FC-RM-130-006/rooms-api.js.md) · [errors.js](FC-RM-130-006/errors.js.md) · [rooms-store.js](FC-RM-130-006/rooms-store.js.md) · [TogetherRoomPanel.vue](FC-RM-130-006/TogetherRoomPanel.vue.md) · [rooms.spec.js](FC-RM-130-006/rooms.spec.js.md) | 일반 멤버와 오래된 버전의 요청은 거부되고, 방장이 위임하면 로그가 한 건 남는다. 백엔드 138건, Vitest 100건, 작업 브랜치 방 화면 Playwright 9건 통과. |
| `FC-RM-130-007` | [삭제 범위와 확인](FC-RM-130-007/README.md) | 명세 삭제 항목. 배포 코드에 끊김 후 2분 방장 위임 구현이 없는 것을 확인했다. 실제 연결 만료 시 방장이 유지되는 회귀 검증은 FC-RM-130-011에 포함한다. |
| `FC-RM-130-008` | [V12__room_membership_exit.sql](FC-RM-130-008/V12__room_membership_exit.sql.md) · [RoomAdministration.java](FC-RM-130-008/RoomAdministration.java.md) · [RoomController.java](FC-RM-130-008/RoomController.java.md) · [RoomDao.java](FC-RM-130-008/RoomDao.java.md) · [RoomDao.xml](FC-RM-130-008/RoomDao.xml.md) · [ErrorCode.java](FC-RM-130-008/ErrorCode.java.md) · [RoomApiTest.java](FC-RM-130-008/RoomApiTest.java.md) · [rooms-api.js](FC-RM-130-008/rooms-api.js.md) · [errors.js](FC-RM-130-008/errors.js.md) · [rooms-store.js](FC-RM-130-008/rooms-store.js.md) · [TogetherRoomPanel.vue](FC-RM-130-008/TogetherRoomPanel.vue.md) · [rooms.spec.js](FC-RM-130-008/rooms.spec.js.md) | V11→V12 적용, 백엔드 139건·Vitest 100건·방 화면 Playwright 9건 통과. 별도 Chrome 컨텍스트 두 개로 실제 API·MySQL에 접속해 비밀번호 오류, 나가기·같은 멤버 ID 재입장, 그만두기, 마지막 멤버의 방 닫힘까지 확인했다. |
| `FC-RM-130-010` | [pom.xml](FC-RM-130-010/pom.xml.md) · [RoomDao.java](FC-RM-130-010/RoomDao.java.md) · [RoomDao.xml](FC-RM-130-010/RoomDao.xml.md) · [RoomSocketConfig.java](FC-RM-130-010/RoomSocketConfig.java.md) · [RoomSignalHandler.java](FC-RM-130-010/RoomSignalHandler.java.md) · [RoomApiTest.java](FC-RM-130-010/RoomApiTest.java.md) · [roomMedia.js](FC-RM-130-010/roomMedia.js.md) · [rooms.js](FC-RM-130-010/rooms.js.md) · [RoomSeatAvatar.vue](FC-RM-130-010/RoomSeatAvatar.vue.md) · [TogetherRoomPanel.vue](FC-RM-130-010/TogetherRoomPanel.vue.md) · [vite.config.js](FC-RM-130-010/vite.config.js.md) | 백엔드 140건·Vitest 100건·방 화면 Playwright 9건 통과. 실서버에 붙인 Chrome 두 컨텍스트에서 양방향 영상 프레임을 확인했고, 음성 트랙 없이 송출을 끄면 상대 영상도 제거됐다. 서로 다른 외부망·TURN·30인 동시 검증은 남아 있다. |
| `FC-RM-130-011` | [RoomPresence.java](FC-RM-130-011/RoomPresence.java.md) · [RoomSignalHandler.java](FC-RM-130-011/RoomSignalHandler.java.md) · [RoomAdmission.java](FC-RM-130-011/RoomAdmission.java.md) · [RoomController.java](FC-RM-130-011/RoomController.java.md) · [RoomDao.java](FC-RM-130-011/RoomDao.java.md) · [RoomSnapshot.java](FC-RM-130-011/RoomSnapshot.java.md) · [RoomSnapshotService.java](FC-RM-130-011/RoomSnapshotService.java.md) · [RoomDao.xml](FC-RM-130-011/RoomDao.xml.md) · [V13__room_presence_expiry.sql](FC-RM-130-011/V13__room_presence_expiry.sql.md) · [RoomApiTest.java](FC-RM-130-011/RoomApiTest.java.md) · [roomMedia.js](FC-RM-130-011/roomMedia.js.md) · [roomMedia.spec.js](FC-RM-130-011/roomMedia.spec.js.md) · [TogetherRoomPanel.vue](FC-RM-130-011/TogetherRoomPanel.vue.md) | V12→V13 적용. 실제 소켓과 고정 시계로 119초 복구, 120초 만료, 멤버·방장 유지와 새 입장을 확인했다. 백엔드 141건·Vitest 103건·방 화면 Playwright 9건 통과. |
| `FC-RM-130-012` | [RoomActivityService.java](FC-RM-130-012/RoomActivityService.java.md) · [RoomController.java](FC-RM-130-012/RoomController.java.md) · [RoomDao.java](FC-RM-130-012/RoomDao.java.md) · [RoomDao.xml](FC-RM-130-012/RoomDao.xml.md) · [RoomSignalHandler.java](FC-RM-130-012/RoomSignalHandler.java.md) · [RoomApiTest.java](FC-RM-130-012/RoomApiTest.java.md) · [rooms-api.js](FC-RM-130-012/rooms-api.js.md) · [RoomActivityPanel.vue](FC-RM-130-012/RoomActivityPanel.vue.md) · [TogetherRoomPanel.vue](FC-RM-130-012/TogetherRoomPanel.vue.md) · [rooms.spec.js](FC-RM-130-012/rooms.spec.js.md) | 비멤버 접근 차단, 닉네임 표시, 다음 페이지, 브라우저에서 활동 목록 확인. 백엔드 142건·Vitest 103건·방 화면 Playwright 9건 통과. |
| `FC-RM-130-013` | [RoomSettingsRequest.java](FC-RM-130-013/RoomSettingsRequest.java.md) · [RoomAdministration.java](FC-RM-130-013/RoomAdministration.java.md) · [RoomController.java](FC-RM-130-013/RoomController.java.md) · [RoomDao.java](FC-RM-130-013/RoomDao.java.md) · [RoomDao.xml](FC-RM-130-013/RoomDao.xml.md) · [RoomSnapshot.java](FC-RM-130-013/RoomSnapshot.java.md) · [RoomSnapshotService.java](FC-RM-130-013/RoomSnapshotService.java.md) · [RoomSignalHandler.java](FC-RM-130-013/RoomSignalHandler.java.md) · [ErrorCode.java](FC-RM-130-013/ErrorCode.java.md) · [RoomApiTest.java](FC-RM-130-013/RoomApiTest.java.md) · [rooms-api.js](FC-RM-130-013/rooms-api.js.md) · [errors.js](FC-RM-130-013/errors.js.md) · [rooms.js](FC-RM-130-013/rooms.js.md) · [RoomSettingsForm.vue](FC-RM-130-013/RoomSettingsForm.vue.md) · [TogetherRoomPanel.vue](FC-RM-130-013/TogetherRoomPanel.vue.md) · [rooms.spec.js](FC-RM-130-013/rooms.spec.js.md) | 방장·정원·버전 검증, 비밀번호 유지와 변경, 기존 멤버 입장, 수정 화면을 확인했다. 백엔드 143건·Vitest 103건·방 화면 Playwright 10건 통과. |
| `FC-RM-130-016` | [RoomSeatUpdateRequest.java](FC-RM-130-016/RoomSeatUpdateRequest.java.md) · [RoomAdmission.java](FC-RM-130-016/RoomAdmission.java.md) · [RoomController.java](FC-RM-130-016/RoomController.java.md) · [RoomDao.java](FC-RM-130-016/RoomDao.java.md) · [RoomDao.xml](FC-RM-130-016/RoomDao.xml.md) · [RoomSignalHandler.java](FC-RM-130-016/RoomSignalHandler.java.md) · [RoomApiTest.java](FC-RM-130-016/RoomApiTest.java.md) · [rooms-api.js](FC-RM-130-016/rooms-api.js.md) · [rooms.js](FC-RM-130-016/rooms.js.md) · [roomMedia.js](FC-RM-130-016/roomMedia.js.md) · [TogetherJoinPanel.vue](FC-RM-130-016/TogetherJoinPanel.vue.md) · [TogetherRoomPanel.vue](FC-RM-130-016/TogetherRoomPanel.vue.md) · [rooms.spec.js](FC-RM-130-016/rooms.spec.js.md) | 기존 입장 ID를 유지하고, 오래된 버전을 거부하며, 영물로 변경하면 영상 동의가 해제됨을 확인했다. 백엔드 144건·Vitest 103건·방 화면 Playwright 10건 통과. |
| `FC-RM-140-005` | [V14__remove_room_invites.sql](FC-RM-140-005/V14__remove_room_invites.sql.md) · [BackendApplicationTests.java](FC-RM-140-005/BackendApplicationTests.java.md) · [references.js](FC-RM-140-005/references.js.md) · [setup-rooms.spec.js](FC-RM-140-005/setup-rooms.spec.js.md) | 초대 코드 스키마와 참조 화면을 제거했다. MySQL V13의 초대 코드 연결 이력을 준비해 V14 후 해당 이력의 방·퇴장 사유·종료 시각 보존과 초대 코드 테이블 삭제를 확인했다. 백엔드 144개, Vitest 104개, 수련방 E2E 10개 통과. |
| `FC-RM-150-017` | [V15__room_notice_replies.sql](FC-RM-150-017/V15__room_notice_replies.sql.md) · [RoomNoticeService.java](FC-RM-150-017/RoomNoticeService.java.md) · [RoomController.java](FC-RM-150-017/RoomController.java.md) · [RoomDao.java](FC-RM-150-017/RoomDao.java.md) · [RoomDao.xml](FC-RM-150-017/RoomDao.xml.md) · [RoomApiTest.java](FC-RM-150-017/RoomApiTest.java.md) · [rooms.js](FC-RM-150-017/rooms.js.md) · [TogetherNoticePanel.vue](FC-RM-150-017/TogetherNoticePanel.vue.md) · [rooms.spec.js](FC-RM-150-017/rooms.spec.js.md) | 방 소개, 닉네임 규칙, 고정 공지, 시간순 답변을 실제 API와 연결했다. 비멤버 거부와 숨김 항목 제외를 MySQL에서 검증하고, 수련방의 공지 바부터 패널 복귀까지 브라우저에서 검증했다. 백엔드 145개, Vitest 104개, 수련방 E2E 10개 통과. |
| `FC-RM-150-018` | [V16__room_notice_activity.sql](FC-RM-150-018/V16__room_notice_activity.sql.md) · [RoomService.java](FC-RM-150-018/RoomService.java.md) · [RoomNoticeService.java](FC-RM-150-018/RoomNoticeService.java.md) · [RoomController.java](FC-RM-150-018/RoomController.java.md) · [RoomDao.java](FC-RM-150-018/RoomDao.java.md) · [RoomDao.xml](FC-RM-150-018/RoomDao.xml.md) · [RoomApiTest.java](FC-RM-150-018/RoomApiTest.java.md) · [rooms.js](FC-RM-150-018/rooms.js.md) · [TogetherNoticePanel.vue](FC-RM-150-018/TogetherNoticePanel.vue.md) · [rooms.spec.js](FC-RM-150-018/rooms.spec.js.md) | 방장 전용 공지 작성·고정·해제·숨김 삭제와 등록 활동을 추가했다. 공지 관리 권한·길이·동시 수정·활동 기록과 화면의 공지 바 갱신을 확인했다. 백엔드 146개, Vitest 104개, 수련방 E2E 10개 통과. |
| `FC-RM-150-019` | [ErrorCode.java](FC-RM-150-019/ErrorCode.java.md) · [RoomNoticeService.java](FC-RM-150-019/RoomNoticeService.java.md) · [RoomController.java](FC-RM-150-019/RoomController.java.md) · [RoomDao.java](FC-RM-150-019/RoomDao.java.md) · [RoomDao.xml](FC-RM-150-019/RoomDao.xml.md) · [RoomApiTest.java](FC-RM-150-019/RoomApiTest.java.md) · [rooms.js](FC-RM-150-019/rooms.js.md) · [TogetherNoticePanel.vue](FC-RM-150-019/TogetherNoticePanel.vue.md) · [rooms.spec.js](FC-RM-150-019/rooms.spec.js.md) | 멤버가 방 닉네임으로 답변을 작성하고, 답변 작성자 또는 방장이 숨김 삭제한다. 재가입한 작성자의 권한, 다른 공지에 속한 답변 삭제 거절, 공백·길이 제한, Enter 제출을 검증했다. 백엔드 147개, Vitest 104개, 수련방 E2E 10개 통과. |
| `FC-RM-900-009` | [RoomActivityCleanupJob.java](FC-RM-900-009/RoomActivityCleanupJob.java.md) · [RoomDao.java](FC-RM-900-009/RoomDao.java.md) · [RoomDao.xml](FC-RM-900-009/RoomDao.xml.md) · [V17__room_activity_retention.sql](FC-RM-900-009/V17__room_activity_retention.sql.md) · [RoomApiTest.java](FC-RM-900-009/RoomApiTest.java.md) | 명세서의 활동 유형별 기록 지점을 확인하고 매일 한국 시간 03:30에 90일 초과 로그를 삭제하도록 했다. MySQL에서 경계의 1마이크로초 전·일치·후를 검증했다. 백엔드 148개 통과. |
| `FC-RM-900-020` | [RoomInactiveHostJob.java](FC-RM-900-020/RoomInactiveHostJob.java.md) · [RoomAdministration.java](FC-RM-900-020/RoomAdministration.java.md) · [RoomDao.java](FC-RM-900-020/RoomDao.java.md) · [RoomDao.xml](FC-RM-900-020/RoomDao.xml.md) · [RoomController.java](FC-RM-900-020/RoomController.java.md) · [RoomApiTest.java](FC-RM-900-020/RoomApiTest.java.md) | 한국 시간 03:40에 30일 초과 미접속 방장을 찾아 최근 입장 멤버 중 무작위로 위임하고 `HOST_CHANGED(INACTIVE)`를 기록한다. 최근 오프라인 멤버에게 위임, 정확히 30일인 방장 유지, 후보 없음, 수동 위임 화면을 확인했다. 백엔드 149개와 방장 위임 E2E 1개 통과. |
| `FC-SE-110-012` | [RoomAdministration.java](FC-SE-110-012/RoomAdministration.java.md) · [RoomDao.java](FC-SE-110-012/RoomDao.java.md) · [RoomNoticeService.java](FC-SE-110-012/RoomNoticeService.java.md) · [RoomPresence.java](FC-SE-110-012/RoomPresence.java.md) · [RoomSignalHandler.java](FC-SE-110-012/RoomSignalHandler.java.md) · [UserDao.java](FC-SE-110-012/UserDao.java.md) · [AccountLifecycleTransaction.java](FC-SE-110-012/AccountLifecycleTransaction.java.md) · [AccountPurgeServiceImpl.java](FC-SE-110-012/AccountPurgeServiceImpl.java.md) · [UserServiceImpl.java](FC-SE-110-012/UserServiceImpl.java.md) · [V18__room_account_purge.sql](FC-SE-110-012/V18__room_account_purge.sql.md) · [RoomDao.xml](FC-SE-110-012/RoomDao.xml.md) · [UserDao.xml](FC-SE-110-012/UserDao.xml.md) · [RoomApiTest.java](FC-SE-110-012/RoomApiTest.java.md) · [SettingsPanel.vue](FC-SE-110-012/SettingsPanel.vue.md) · [rooms.js](FC-SE-110-012/rooms.js.md) · [setup-rooms.spec.js](FC-SE-110-012/setup-rooms.spec.js.md) · [auth.spec.js](FC-SE-110-012/auth.spec.js.md) | 세 방의 멤버십·접속 종료, 방장 무작위 위임, 빈 방 닫힘, 소켓 종료, 동시 탈퇴 재시도, 계정 삭제 후 공지·답변·활동 보존을 MySQL에서 검증했다. |

## 구현 완료 검증

- 기능 명세서 v1.2의 적용 18개와 삭제 3개를 ID 오름차순으로 구현하고 해당 ID별 커밋에 기록했다.
- MySQL 8.4의 기존 시험 스키마를 V18까지 갱신해 Maven `verify` 151개를 통과했다. 빈 스키마에도 Flyway V1–V18을 적용하고 부팅 검증 2개를 통과했다.
- 프론트엔드 Vitest 105개와 Vite 프로덕션 빌드, Playwright 77개를 통과했다. 외부 로그인 및 별도 와이어프레임·시안 디렉터리가 필요한 125개는 기본 환경에서 건너뛰었다.
- 별도 Chrome 컨텍스트 두 개에서 실제 Spring API와 MySQL로 비밀번호 오입력 거절, 재입장 시 멤버 유지, 방 그만두기와 닫힘을 확인했다. WebRTC로 양쪽 영상이 디코딩되고 공유를 끄면 원격 영상이 사라졌다. 공지 작성, 답변 등록·삭제도 다른 컨텍스트에 실시간 반영됐다.
- 영상 검증은 같은 호스트에서 수행했다. 시연 전 서로 다른 네트워크의 연결 확인과 TURN 사용 결정이 남아 있다.

## 개발 계획 작성 당시의 검증 결과

- 이 개발 계획 문서를 추가하고, 사용자 요청에 따라 v1.2의 21개 기능 ID를 오름차순으로 정리해 각 ID에 백엔드와 프론트 작업을 기록했다. 기능명세서 및 애플리케이션 코드는 분석 근거로 사용했다.
- v1.2 합동 수련방의 21개 행 중 적용 18개·삭제 3개가 추적표와 일치했다. 목록·화면 ID, ERD·DDL 초안, 실제 마이그레이션, 와이어프레임과 기존 패널을 비교했다. 문서의 로컬 링크가 연결되고 작업 전후 명세서 파일의 SHA-256이 같은지 확인했다.
- Node 24.22.1에서 기존 `setup-rooms.spec.js` Vitest 6건과 `e2e/rooms.spec.js` Playwright 6건이 통과했다. Playwright 파일 6건 중 합동 수련방을 직접 다룬 테스트는 3건이다. 이번 결과는 기존 예시 데이터 화면의 기준선이다. 신규 방 API·DB 마이그레이션·실시간 연결·영상 부하 검증은 구현 단계에 남아 있다.
