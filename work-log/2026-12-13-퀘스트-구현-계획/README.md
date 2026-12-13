# 퀘스트 명세·구현과 검증 기록

2026-12-13 · feat/kjh · d8c9a53 기준 · **일일 7개 중 4개, 주간 40개 중 15개**

[기능 ID별 개발 계획](기능별-개발-계획.md) · [14개 답변과 판정 사례](결정사항.md) · [전체 47개 목록](퀘스트-목록/catalog-v1.json.md) · [기능명세서 v1.2](../../docs/project%20plan/LearningMate_기능명세서_v1.2.xlsx)

## 최종 결과

수련록 메모부터 실제 지급과 성장·랭킹 연동까지 계획의 18개 기능 ID를 작업 단위로 구현·검증했다. [기능별 변경 파일과 확인 결과](#기능별-구현과-검증)에서 개별 설명과 코드 예시를 확인할 수 있다. 별도 [수련방 기록](../2026-12-13-합동-수련방-패키지-구조-정리/README.md)에 패키지 이동과 선언부 주석을 정리했다.

- [서버 목록](../../backend/src/main/resources/quest/catalog-v1.json)에서 읽은 47개 후보를 회원과 기간별로 뽑는다. 승인한 목록의 적용일을 기준으로 일일과 주간 버전을 따로 결정한다. 서버가 실적과 지급액을 계산하므로 프론트엔드 빌드에서 서버 JSON을 참조하지 않는다.
- [V20](../../backend/src/main/resources/db/migration/V20__training_record_note.sql)에서 메모를 추가하고 [V21](../../backend/src/main/resources/db/migration/V21__quest_period_indexes.sql)에서 두 기간 인덱스를 추가했다. 메모는 화면과 서버 모두 2,000자까지 허용한다. 미전송 시 유지하고 공백은 지운다.
- [ERD와 API](../../docs/backend/00-erd.md)에 지급 경로를 기록했다. 수령 확인 시 절기 배율을 적용하지 않는다. 퀘스트·출관 정산이 겹쳐도 같은 회원의 내공과 경지를 한 트랜잭션씩 갱신한다. 랭킹은 다음 성공 집계에 반영한다.
- [기능명세서](../../docs/project%20plan/LearningMate_기능명세서_v1.2.xlsx)에서 퀘스트 6건, 수련록 2건, 오늘 내공 1건, 영웅담 2건을 완료로 표시했다. 경지 상승·캐릭터·무인 성장·절기는 퀘스트와 연동한 범위만 검증하여 진행 중으로 구분했다. 랭킹의 기존 상태는 유지했다. [저장소 안내](../../README.md)의 해당 기능 완료 수도 맞췄다.
- 파일 이동·삭제는 앞서 기록한 수련방 구조 변경에 한정된다. 퀘스트 구현 중 제거한 것은 임시 브라우저 추첨과 메모리 수령 상태다.

### 최종 검증

| 범위 | 방법과 결과 |
| --- | --- |
| 백엔드 | 별도 MySQL 8.4의 13317 포트에서 Maven `-o clean package` 178건 성공, 실패·건너뜀 0건. 첫 clean 시 테스트 서버가 JAR를 사용해 종료 후 전체 재실행 |
| 프론트엔드 | Vitest 107건 통과, Vite 배포 빌드·ESLint·Oxlint 성공 |
| 브라우저 | 기본 Playwright 87건 통과. 환경 설정이 필요한 캡처·실서버 127건 기본 제외. 별도 실행으로 성장·영웅담·퀘스트 화면 캡처 8건과 실제 지급 통합 테스트 통과 |
| 실제 지급 | 13318 포트의 별도 테스트 DB에 V19부터 V21까지 적용. 최종 JAR와 빌드 화면으로 새 계정 두 명을 확인했다. 출관 120과 퀘스트 20이 각각 한 건으로 기록되고 잔액은 140이었다. 수령 근거의 과제 지표·목표·실적은 todayMinutes·30·120이었다. 재수령해도 잔액이 같았고 다른 회원은 0이었다. 테스트 서버 종료와 임시 계정 정리 완료 |
| 랭킹 | 고정 시계와 별도 일반 회원으로 실제 HTTP 입관·출관·메모·수령 후 집계 서비스 호출. 지급 전 정각 결과 보존, 다음 시간대 누적과 주간에 한 번만 반영 |
| 명세 | 19개 시트의 변경 대상 21셀과 나머지 값·수식·스타일 대조. 요구사항과 화면의 완료 합계 모두 92 → 103. 오류 셀 0개 |
| 작업 기록 | 변경 코드와 리소스 87개에 설명 링크 확인. 18개 기능 ID별 커밋과 기록 대조. 구현 종료 당시 원격 푸시 없음 |

### 커밋 순서

- `53e856f` refactor(room): 합동 수련방을 역할별 패키지로 분리
- `587b216` feat(quest): FC-QT-900-006 일일·주간 후보 47개를 리소스로 통합
- `86462f3` docs(quest): 확정 규칙과 기능 ID별 구현·검증 계획 반영
- `23cd5b1` feat(rc): FC-RC-120-005 수련록 메모 작성·변경·삭제 지원
- `b3d9fa9` feat(rc): FC-RC-110-004 본인 수련 상세에서 저장 메모 다시 표시
- `dbb068e` feat(qt): FC-QT-900-006 서버에서 기간별 목록 검증과 회원별 고정 추첨
- `22558db` feat(qt): FC-QT-100-004 종료일 기준 주간·일일 진행 지표 23개 계산
- `fd02126` feat(qt): FC-QT-100-002 로그인 회원의 일일 퀘스트 4개와 수령 상태 조회
- `f0089b2` feat(qt): FC-QT-100-003 첫 주 가입일을 반영한 주간 15개 조회와 상태 배치
- `6e2dc43` feat(qt): FC-QT-100-001 서버 기준 일일·주간 탭과 자정 갱신 연결
- `c727eba` feat(qt): FC-QT-100-005 수령 재검증과 원장·내공 단일 지급 구현
- `b69aabe` feat(tr): FC-TR-120-023 경지 도달 시 최초 수령에만 승급 연출 표시
- `5e542ee` feat(yd): FC-YD-100-003 캐릭터에 회원별 잔액과 다음 경지 표시
- `d92feed` feat(yd): FC-YD-100-006 한국 날짜별 지급 원장으로 연무장 오늘 내공 표시
- `3802573` feat(gr): FC-GR-100-002 성장 단계와 동작을 실시간 내공에 연결
- `316af2e` feat(gr): FC-GR-110-005 회원의 실제 경지에 따라 영웅담 열람 범위 갱신
- `e1cbc54` feat(gr): FC-GR-110-006 잠긴 장의 실제 필요 내공과 해금 경계 반영
- `83d34fa` test(st): FC-ST-100-004 실제 출관·메모·수령 후 누적과 주간 랭킹 검증
- `2ab659f` test(st): FC-ST-900-009 정각 집계 전후의 퀘스트 점수 보존 검증
- `265b050` feat(tr): FC-TR-120-035 절기 안내에서 퀘스트 제외와 정액 지급 검증
- `a0da543` test(cm): FC-CM-000-007 한국 자정 경계의 일일·주간 귀속 검증
- `cd7a8e6` docs(room): 선언별 처리 순서와 권한·예외·재접속 조건 정리
- `3cc5ff0` style(주석): 선언부-주석 퀘스트와 수련록·성장 연동 흐름의 선언부 주석 정리
- `4b91232` test(통합): 브라우저-통합-검증 실서버 두 기기 수령 검증과 모의 테스트 격리
- `abf8e89` test(qt): FC-QT-100-005-지급-근거 지급 지표 보존과 성장 저장 실패 롤백 검증
- `d695742` docs(room): 입장 상태 구성과 검증 단계의 주석 구분
- `31c9e51` test(qt): FC-QT-100-004-복수-목표 한 회차로 순공 30분·90분 동시 달성과 개별 지급 검증

## 계획 수립 당시의 목적과 순서

1. [합동 수련방 패키지 정리](../2026-12-13-합동-수련방-패키지-구조-정리/README.md)에서 역할별 경로와 의존 관계를 바로잡고 기존 API·웹소켓 테스트를 확인했다.
2. 사용자 답변에 따라 기능명세서와 목록, 기존 화면 예시의 판정 기준을 맞췄다. 계획 완료 4개와 타임랩스 2개를 제거했다. 일일·주간 추첨 수와 유지한 항목의 보상은 그대로다.
3. 수련록 메모 → 서버 목록·추첨 → 종료 기록 집계 → 일일·주간 조회 → 탭 갱신 → 수령 → 성장·랭킹 순서로 기능별 선행 작업과 검증 기준을 작성했다.

## 계획 수립 당시의 명세와 근거

| 파일·시트 | 변경 내용 |
| --- | --- |
| 기능명세서_퀘스트 5~10행 | 기존 6개 기능 ID를 유지했다. 후보 수, 첫 주 제한, 시간·날짜·메모·방 기준, 재판정·지급·버전 규칙을 변경했다. FC-QT-900-006은 리소스 작업이 시작돼 진행 중으로 표시했다. |
| 기능명세서_수련록 7~8행 | 기존 FC-RC-110-004 상세와 FC-RC-120-005 수정에 회차별 선택 메모를 포함했다. 메모만 비울 수 있고 수련 기록은 삭제할 수 없다. |
| 기능명세서_공통 10행, 기능명세서_성장 8~10·14·17~18·20행, 기능명세서_통계·랭킹 10행 | 수령일 귀속, 실제 내공·경지·영웅담과 다음 집계 연동, 절기 배율 제외를 명시했다. |
| 요구사항 목록, 화면 목록, 작성 기준 | 수련록과 퀘스트 요약, 관련 성장 문구와 개정 이력을 맞췄다. 삭제한 것은 개별 후보이므로 기능 ID와 집계 범위는 유지했다. |
| [저장소 README](../../README.md) · [ERD](../../docs/backend/00-erd.md) | 메모와 후보 수·계산 정책을 일치시켰다. ERD의 note 열은 추가 예정으로 구분했다. |

## 초기 리소스 변경과 파일별 설명

| 파일 | 역할 |
| --- | --- |
| [catalog-v1.json](퀘스트-목록/catalog-v1.json.md) | 이전 frontend/src/lib/quests.js의 후보 데이터를 backend/src/main/resources/quest/catalog-v1.json으로 옮기고 확정 목록으로 갱신 |
| [quests.js](퀘스트-목록/quests.js.md) | 서버 JSON을 임시로 읽고 한 회차의 실제 순공과 한국 종료일로 필터링 |
| [QuestPanel.vue](퀘스트-목록/QuestPanel.vue.md) | 계획 지표 제거, 밤 21시와 인정 회차의 순공·목표를 적용 |
| [quests.spec.js](퀘스트-목록/quests.spec.js.md) | 목록·코드·중복·제외·시간 경계 테스트 |

이 단계에서는 화면 예시와 후보 통합까지 진행했다. 이후 실제 메모 작성, 서버 추첨과 진행도 계산, 보상 지급과 성장 동기화로 전환했다.

## 계획 수립 당시 검증 결과

- 명세서 8개 시트의 변경 대상 75셀을 확인했다. 원본 19개 시트의 기존 수식·스타일·병합·필터·틀 고정과 나머지 셀의 값이 동일했다. 요구사항 및 화면 목록 완료 합계는 각 92건이다. 새 완료 처리는 없다.
- 별도 MySQL DB에서 Maven 테스트 156개 통과. 프론트 Vitest 109개 통과, Vite 빌드 성공, 변경 JS·Vue의 ESLint와 Oxlint 통과.
- Playwright 실행 시 첫 필터가 Windows 명령 해석 과정에서 분리되어 실행되지 않았다. 같은 조건을 Playwright CLI에 직접 전달해 수련방·랭킹 11개와 퀘스트 화면 3개가 통과했다. 모의 API와 화면 캡처를 사용했다. 실제 지급 확인은 포함하지 않는다.
- JSON과 표의 47개 항목, 추첨 수, 제외 코드, 일요일 가입 시 후보 32개, 명세의 기능 ID와 계획을 대조했다.

## 앞선 develop 병합과 검토 기록

- `feat/kjh`의 `2c12693`에 원격 `origin/develop`의 `5b8fbcd`([PR #24](https://github.com/wuxiaMate/learning-mate/pull/24))를 병합했다. 두 부모를 가진 `d8c9a53`을 만들고 원격 develop 커밋이 포함됐음을 확인했다. 원격 푸시는 하지 않았다.
- 첫 부모와 비교한 병합 변경은 101개 파일이다. 백엔드 16개, 프론트 15개, 명세서 1개, 기존 작업 기록 69개다. 삭제·이동은 없다. 파일별 코드 설명은 [수련록 통합 검증](../2026-12-11-수련록-통합-검증/README.md), [월간 달력](../2026-12-11-수련록-월간-달력/README.md), [수련 상세](../2026-12-11-수련록-서버-상세와-기록-보존/README.md), [조건 검색](../2026-12-11-수련록-조건-검색/README.md), [수정](../2026-12-11-수련록-기록-수정/README.md), [입관 저장](../2026-12-11-입관-과목과-시험-서버-저장/README.md)에 있다. 입관 서비스에 과목·시험 검증과 기존 수련방 상태 알림이 함께 남았음을 확인했다.
- 유일한 충돌 파일은 [명세서 v1.2](../../docs/project%20plan/LearningMate_기능명세서_v1.2.xlsx)다. 현재 브랜치의 합동 수련방 변경과 삭제 조건부 서식을 유지하고 [수련 완료 표시](../2026-12-11-수련-구현-완료-표시/README.md) 23개를 합쳤다. 19개 시트 전체의 값과 수식을 비교해 수련 P열 23개만 바뀌고 7·10·11·12·28행은 공란임을 확인했다. 요구사항·화면 목록의 수식 결과 캐시를 갱신하고 각각 완료 92건, 수식 오류 0건을 확인했다. 퀘스트 시트는 그대로다.
- 명세 6행과 관련 시트, ERD, Vue 화면, 서버 요청·매퍼·마이그레이션, 와이어프레임 3장을 대조했다. Node로 목록 8+45개, 고유 코드 53개, 지표 26개와 주간 누락 9개 지표·16개 항목을 확인했다.
- 병합 후 MySQL 테스트 DB(13317)로 Maven 테스트 156개, 프론트 Vitest 105개 통과. Vite 빌드 성공. 모의 API 기반 Playwright 수련록·수련·과목·시험·수련방 38개 통과. `git diff --check HEAD^1 HEAD` 통과. 퀘스트 지급 자체는 아직 구현 전이다.
- 당시 검토에서 직접 작성한 기록은 이 `README.md`와 [결정사항.md](결정사항.md)다. 병합 커밋과 분리해 작업 폴더에 남겼다. 당시 53개는 개정 전 기준이다.

## 기능별 구현과 검증

앞 절은 계획 수립 당시의 기록이다. 이후 구현은 메모, 목록, 진행도, 조회, 지급, 연동 순으로 진행했다. MySQL 검증은 별도 테스트 DB를 사용한다.

### FC-RC-120-005 · 수련록 메모 작성·변경·삭제 지원

TrainingRecordApiTest 4건 통과. 42초 회차의 수정과 생략 시 유지, 공백 삭제, 타인·진행 중 거부, 2,001자 거부, 순공과 보상 불변을 확인했다.

[EditTrainingRecordRequest.java](FC-RC-120-005/EditTrainingRecordRequest.java.md) · [TrainingRecord.java](FC-RC-120-005/TrainingRecord.java.md) · [V20__training_record_note.sql](FC-RC-120-005/V20__training_record_note.sql.md) · [TrainingRecordDao.xml](FC-RC-120-005/TrainingRecordDao.xml.md) · [TrainingRecordApiTest.java](FC-RC-120-005/TrainingRecordApiTest.java.md) · [RecordEditForm.vue](FC-RC-120-005/RecordEditForm.vue.md) · [records.js](FC-RC-120-005/records.js.md)

### FC-RC-110-004 · 본인 수련 상세에서 저장 메모 다시 표시

TrainingRecordApiTest 4건, Playwright records 5건 통과. 다른 로그인 세션에서 다시 조회하고 타인 요청은 거부했다. 줄바꿈과 태그를 일반 텍스트로 표시한 뒤 삭제를 확인했다.

[TrainingRecordApiTest.java](FC-RC-110-004/TrainingRecordApiTest.java.md) · [records.spec.js](FC-RC-110-004/records.spec.js.md) · [RoundDetail.vue](FC-RC-110-004/RoundDetail.vue.md)

### FC-QT-900-006 · 서버에서 기간별 목록 검증과 회원별 고정 추첨

QuestCatalogTest 3건 통과. 기본 목록은 1970년부터 유효하다. 가입일 월·목·일에 따라 후보 40·36·32개와 중복 없는 15개, 일일 4개, 목록 교체와 재시작 재현성을 검증했다.

[QuestMetric.java](FC-QT-900-006/QuestMetric.java.md) · [QuestPeriod.java](FC-QT-900-006/QuestPeriod.java.md) · [QuestCatalog.java](FC-QT-900-006/QuestCatalog.java.md) · [catalog-v1.json](FC-QT-900-006/catalog-v1.json.md) · [QuestCatalogTest.java](FC-QT-900-006/QuestCatalogTest.java.md)

### FC-QT-100-004 · 종료일 기준 주간·일일 진행 지표 23개 계산

QuestProgressTest와 QuestCatalogTest 6건 통과. 47개 목표의 미달·달성·초과, 1,799/1,800초, 09시·21시, 60·90분, 목표 이력과 입장 행을 확인했다. EXPLAIN에서 회원까지만 검색하던 경로에 기간 인덱스를 추가했다.

[QuestDao.java](FC-QT-100-004/QuestDao.java.md) · [QuestProgress.java](FC-QT-100-004/QuestProgress.java.md) · [V21__quest_period_indexes.sql](FC-QT-100-004/V21__quest_period_indexes.sql.md) · [QuestDao.xml](FC-QT-100-004/QuestDao.xml.md) · [QuestProgressTest.java](FC-QT-100-004/QuestProgressTest.java.md) · [QuestCatalogTest.java](FC-QT-100-004/QuestCatalogTest.java.md)

### FC-QT-100-002 · 로그인 회원의 일일 퀘스트 4개와 수령 상태 조회

QuestApiTest 통과. 실제 HTTP에서 두 기기 결과 일치, 비로그인 거부와 다른 계정 분리, 메모 본문 제외를 확인했다. 탭 표시는 공통 화면 단계에서 연결한다.

[QuestController.java](FC-QT-100-002/QuestController.java.md) · [QuestDao.java](FC-QT-100-002/QuestDao.java.md) · [QuestBoard.java](FC-QT-100-002/QuestBoard.java.md) · [QuestService.java](FC-QT-100-002/QuestService.java.md) · [QuestDao.xml](FC-QT-100-002/QuestDao.xml.md) · [QuestApiTest.java](FC-QT-100-002/QuestApiTest.java.md) · [quests.js](FC-QT-100-002/quests.js.md)

### FC-QT-100-003 · 첫 주 가입일을 반영한 주간 15개 조회와 상태 배치

QuestApiTest 2건 통과. 일요일 23시 59분까지 후보와 목록을 유지하고 다음 월요일 0시에 40개 후보로 복귀했다. 2열과 모바일 배치는 탭 단계에서 확인한다.

[QuestBoard.java](FC-QT-100-003/QuestBoard.java.md) · [QuestService.java](FC-QT-100-003/QuestService.java.md) · [QuestApiTest.java](FC-QT-100-003/QuestApiTest.java.md) · [yard-features.css](FC-QT-100-003/yard-features.css.md)

### FC-QT-100-001 · 서버 기준 일일·주간 탭과 자정 갱신 연결

Vitest 2건과 Playwright 2건 통과. 390px, 자정, 주간 탭 보존, 실패 후 재시도를 확인했다. 로컬 추첨과 수령 Set은 제거하고 검증된 상태만 표시한다.

[quests.spec.js](FC-QT-100-001/e2e-quests.spec.js.md) · [support.js](FC-QT-100-001/support.js.md) · [QuestPanel.vue](FC-QT-100-001/QuestPanel.vue.md) · [quests.spec.js](FC-QT-100-001/__tests__-quests.spec.js.md) · [quests.js](FC-QT-100-001/quests.js.md)

### FC-QT-100-005 · 수령 재검증과 원장·내공 단일 지급 구현

QuestClaimTest와 SessionRewardTest 21건, Playwright 퀘스트 3건 통과. 두 세션의 동시 수령과 출관 정산, 만료 뒤 재시도, 계정·금액 위조, 미달·미선정, 메모 삭제 전후, 트랜잭션 롤백과 응답 유실을 확인했다.

[ErrorCode.java](FC-QT-100-005/ErrorCode.java.md) · [GrowthService.java](FC-QT-100-005/GrowthService.java.md) · [SessionRewardService.java](FC-QT-100-005/SessionRewardService.java.md) · [QuestController.java](FC-QT-100-005/QuestController.java.md) · [QuestDao.java](FC-QT-100-005/QuestDao.java.md) · [ClaimRequest.java](FC-QT-100-005/ClaimRequest.java.md) · [ClaimResult.java](FC-QT-100-005/ClaimResult.java.md) · [QuestService.java](FC-QT-100-005/QuestService.java.md) · [QuestDao.xml](FC-QT-100-005/QuestDao.xml.md) · [QuestClaimTest.java](FC-QT-100-005/QuestClaimTest.java.md) · [quests.spec.js](FC-QT-100-005/quests.spec.js.md) · [support.js](FC-QT-100-005/support.js.md) · [errors.js](FC-QT-100-005/errors.js.md) · [quests.js](FC-QT-100-005/quests.js.md) · [QuestPanel.vue](FC-QT-100-005/QuestPanel.vue.md)

### FC-TR-120-023 · 경지 도달 시 최초 수령에만 승급 연출 표시

QuestClaimTest 5건, Playwright 4건 통과. 내공 980에서 20을 받아 이류가 된 뒤 같은 요청과 재조회에서 승급이 반복되지 않았다.

[QuestClaimTest.java](FC-TR-120-023/QuestClaimTest.java.md) · [quests.spec.js](FC-TR-120-023/quests.spec.js.md) · [support.js](FC-TR-120-023/support.js.md) · [QuestPanel.vue](FC-TR-120-023/QuestPanel.vue.md)

### FC-YD-100-003 · 캐릭터에 회원별 잔액과 다음 경지 표시

QuestClaimTest 6건, Playwright 5건 통과. 다른 회원·미인증 조회와 수령 직후·새로고침 뒤 캐릭터 내공, 경지, 남은 내공을 검증했다.

[GrowthController.java](FC-YD-100-003/GrowthController.java.md) · [QuestClaimTest.java](FC-YD-100-003/QuestClaimTest.java.md) · [quests.spec.js](FC-YD-100-003/quests.spec.js.md) · [support.js](FC-YD-100-003/support.js.md) · [QuestPanel.vue](FC-YD-100-003/QuestPanel.vue.md) · [CharacterStatus.vue](FC-YD-100-003/CharacterStatus.vue.md) · [growth.js](FC-YD-100-003/growth.js.md)

### FC-YD-100-006 · 한국 날짜별 지급 원장으로 연무장 오늘 내공 표시

QuestClaimTest 7건, 캐릭터 Playwright 통과. 전날 수련 보상 300과 오늘 수령한 주간 보상 60은 누적 360, 오늘 60으로 구분되고 다음 날은 0이었다.

[UserGrowthDao.java](FC-YD-100-006/UserGrowthDao.java.md) · [GrowthService.java](FC-YD-100-006/GrowthService.java.md) · [QuestService.java](FC-YD-100-006/QuestService.java.md) · [UserGrowthDao.xml](FC-YD-100-006/UserGrowthDao.xml.md) · [QuestClaimTest.java](FC-YD-100-006/QuestClaimTest.java.md) · [quests.spec.js](FC-YD-100-006/quests.spec.js.md) · [support.js](FC-YD-100-006/support.js.md) · [PlanBoard.vue](FC-YD-100-006/PlanBoard.vue.md)

### FC-GR-100-002 · 성장 단계와 동작을 실시간 내공에 연결

Playwright 성장 테스트 통과. 880에서 900으로 오르면 1.9단계와 세 동작, 다음 단계까지 100이 표시된다. 최고 단계도 다음 경지 없이 렌더링했다.

[quests.spec.js](FC-GR-100-002/quests.spec.js.md) · [GrowthPanel.vue](FC-GR-100-002/GrowthPanel.vue.md)

### FC-GR-110-005 · 회원의 실제 경지에 따라 영웅담 열람 범위 갱신

Playwright 퀘스트 지급 후 이류의 여섯 번째 쪽 열람과 남은 한 쪽의 잠금을 확인했다.

[quests.spec.js](FC-GR-110-005/quests.spec.js.md) · [HeroStoryPanel.vue](FC-GR-110-005/HeroStoryPanel.vue.md) · [growth.js](FC-GR-110-005/growth.js.md)

### FC-GR-110-006 · 잠긴 장의 실제 필요 내공과 해금 경계 반영

영웅담 Playwright 2건 통과. 내공 1,000에서 일류까지 2,000, 2,999에서 1이 표시되고 3,000 도달 즉시 잠금이 해제된다.

[quests.spec.js](FC-GR-110-006/quests.spec.js.md) · [HeroStoryPanel.vue](FC-GR-110-006/HeroStoryPanel.vue.md)

### FC-ST-100-004 · 실제 출관·메모·수령 후 누적과 주간 랭킹 검증

초기 입관 테스트에서 운기 조식과 폐관 동굴을 조합해 400이 발생했다. 운기 조식 장소인 운해정으로 고쳐 재검증했다. 일반 회원으로 실제 입관·출관·메모·수령·재시도·성장 조회 후 다음 집계의 두 랭킹 점수가 일치했다. 30분 경과는 테스트 시계와 마지막 접속 시각으로 재현했다.

[RankingApiTest.java](FC-ST-100-004/RankingApiTest.java.md)

### FC-ST-900-009 · 정각 집계 전후의 퀘스트 점수 보존 검증

RankingApiTest와 RankingRewardEvidenceTest 7건 통과. 지급 전 발행한 순위는 같은 시간대에 바뀌지 않고 다음 집계에 한 번만 반영됐다.

[RankingApiTest.java](FC-ST-900-009/RankingApiTest.java.md)

### FC-TR-120-035 · 절기 안내에서 퀘스트 제외와 정액 지급 검증

프로젝트 절기 계산기로 2026년 12월 7일 대설을 확인했다. 해당 날짜의 지급 테스트에서 순공 30분 퀘스트와 원장 증가량은 20이다. 출관 배율 계산 자체는 이번 범위에서 변경하지 않았다.

[QuestClaimTest.java](FC-TR-120-035/QuestClaimTest.java.md) · [PlanBoard.vue](FC-TR-120-035/PlanBoard.vue.md)

### FC-CM-000-007 · 한국 자정 경계의 일일·주간 귀속 검증

QuestProgressTest와 QuestClaimTest 11건 통과. 월요일 0시 직전·정각·이후 회차와 주간 입장·지급 날짜를 구분했다.

[QuestProgressTest.java](FC-CM-000-007/QuestProgressTest.java.md)

### 선언부-주석 · 퀘스트와 수련록·성장 연동 흐름의 선언부 주석 정리

서버 테스트 44건과 프론트 단위 107건, 빌드·ESLint·Oxlint 통과. 규칙에 맞춰 처리 순서와 실패 조건을 선언 앞에 두고 의존성 이름을 타입에 맞췄다. 수령 안내 문구도 다듬었다.

[EditTrainingRecordRequest.java](선언부-주석/EditTrainingRecordRequest.java.md) · [TrainingRecord.java](선언부-주석/TrainingRecord.java.md) · [GrowthController.java](선언부-주석/GrowthController.java.md) · [GrowthService.java](선언부-주석/GrowthService.java.md) · [SessionRewardService.java](선언부-주석/SessionRewardService.java.md) · [QuestController.java](선언부-주석/QuestController.java.md) · [QuestDao.java](선언부-주석/QuestDao.java.md) · [ClaimRequest.java](선언부-주석/ClaimRequest.java.md) · [ClaimResult.java](선언부-주석/ClaimResult.java.md) · [QuestBoard.java](선언부-주석/QuestBoard.java.md) · [QuestMetric.java](선언부-주석/QuestMetric.java.md) · [QuestPeriod.java](선언부-주석/QuestPeriod.java.md) · [QuestCatalog.java](선언부-주석/QuestCatalog.java.md) · [QuestProgress.java](선언부-주석/QuestProgress.java.md) · [QuestService.java](선언부-주석/QuestService.java.md) · [TrainingRecordApiTest.java](선언부-주석/TrainingRecordApiTest.java.md) · [QuestApiTest.java](선언부-주석/QuestApiTest.java.md) · [QuestClaimTest.java](선언부-주석/QuestClaimTest.java.md) · [QuestProgressTest.java](선언부-주석/QuestProgressTest.java.md) · [QuestCatalogTest.java](선언부-주석/QuestCatalogTest.java.md) · [RankingApiTest.java](선언부-주석/RankingApiTest.java.md) · [support.js](선언부-주석/support.js.md) · [quests.js](선언부-주석/api-quests.js.md) · [GrowthPanel.vue](선언부-주석/GrowthPanel.vue.md) · [HeroStoryPanel.vue](선언부-주석/HeroStoryPanel.vue.md) · [QuestPanel.vue](선언부-주석/QuestPanel.vue.md) · [RecordEditForm.vue](선언부-주석/RecordEditForm.vue.md) · [CharacterStatus.vue](선언부-주석/CharacterStatus.vue.md) · [quests.js](선언부-주석/lib-quests.js.md) · [growth.js](선언부-주석/growth.js.md)

### 브라우저-통합-검증 · 실서버 두 기기 수령 검증과 모의 테스트 격리

13318 테스트 DB와 18087 서버를 별도로 띄워 신규 일반 회원 두 명을 사용했다. 실제 입관 요청의 시작 시각을 두 시간 전으로 지정하고 출관·메모 수정·데스크톱 수령·390px 모바일 재수령·새로고침을 확인했다. 수련 120과 메모 10이 각각 한 줄, 잔액 130이었다. QUEST_E2E_MEMBER와 QUEST_E2E_OTHER는 전용 빈 계정의 무호다. 모의 테스트에서 방 목록 401과 복구 준비 전 시계 이동이 발생해 방 목록을 격리하고 표시 완료를 기다렸다. 두 테스트를 각각 두 번 재검증했다.

[quest-integration.spec.js](브라우저-통합-검증/quest-integration.spec.js.md) · [support.js](브라우저-통합-검증/support.js.md) · [training.spec.js](브라우저-통합-검증/training.spec.js.md)

### FC-QT-100-005-지급-근거 · 지급 지표 보존과 성장 저장 실패 롤백 검증

QuestClaimTest와 RankingApiTest 15건 통과. 성장 버전의 DB 한계로 마지막 쓰기를 실패시킨 후 수령 가능 상태와 원장 합계 0을 확인했다. 지급 근거에 지표명·목표·실제 집계만 저장한다.

[QuestDao.java](FC-QT-100-005-지급-근거/QuestDao.java.md) · [QuestService.java](FC-QT-100-005-지급-근거/QuestService.java.md) · [QuestDao.xml](FC-QT-100-005-지급-근거/QuestDao.xml.md) · [QuestClaimTest.java](FC-QT-100-005-지급-근거/QuestClaimTest.java.md)

### FC-QT-100-004-복수-목표 · 한 회차로 순공 30분·90분 동시 달성과 개별 지급 검증

Maven clean package 178건 통과. 같은 기간의 90분 회차 한 건으로 목표 30분과 90분이 둘 다 달성되어 20과 40이 따로 지급됐다. 진행도 집계와 메모 검증의 선언부 설명도 보완했다.

[QuestProgress.java](FC-QT-100-004-복수-목표/QuestProgress.java.md) · [TrainingRecordApiTest.java](FC-QT-100-004-복수-목표/TrainingRecordApiTest.java.md) · [QuestClaimTest.java](FC-QT-100-004-복수-목표/QuestClaimTest.java.md)

## 2026-12-14 · 퀘스트 브랜치 푸시와 develop 대상 PR 갱신

- `feat/kjh`의 퀘스트 구현을 `develop`에서 검토할 수 있도록 원격 상태와 열린 PR을 확인했다. 첫 푸시 시점에 로컬과 원격이 모두 `23aae81`이었다.
- 같은 브랜치에서 `develop`으로 열린 [초안 PR #25](https://github.com/wuxiaMate/learning-mate/pull/25)의 제목과 본문을 갱신했다. 저장소 템플릿과 PR #22, #24를 참고해 기존 합동 수련방 설명과 스크린샷을 유지하고 일일·주간 퀘스트, 내공 지급, DB 변경, 테스트 결과와 검토 항목을 추가했다.
- GitHub에서 제목과 본문이 작성한 내용과 일치하고 대상이 `develop`임을 확인했다. `origin/develop`의 `72cc996` 기준으로 `git diff --check origin/develop...HEAD`가 통과했고 `git merge-tree --write-tree --name-only origin/develop HEAD`에서 충돌이 없었다.
- 이번 단계에서 변경한 저장소 파일은 [이 작업 기록](README.md) 하나다. PR의 테스트 수치는 구현 단계에서 확인한 결과이며 이번에는 테스트를 다시 실행하지 않았다.
