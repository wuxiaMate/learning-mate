# 성장 기능명세 v1.2 구현 대조

2026-12-21 기준 feat/realm-characters 브랜치(cfb54c4 및 미커밋 캐릭터 변경 포함)에서 [명세서](../../docs/project%20plan/LearningMate_기능명세서_v1.2.xlsx)의 기능명세서_성장 5~21행을 확인했다. 구현 완료 열과 별개로 기능상세를 서버 판정, 저장, 표시, 사용자 조작 순으로 비교했다. 변경 파일은 이 README.md 하나다.

핵심 미구현 3건, 부분 구현 6건, 규칙 불일치 4건, 구현 확인 4건이다. 기능마다 한 번만 집계했다. 규칙 불일치 중 영웅담 2건은 성장 단계 계산에 의존한다.

| 행 | 기능 ID | 기능 | 판정 | 코드 근거와 남은 작업 |
|---|---|---|---|---|
| 5 | FC-TR-120-022 | 내공 보상 판정 | 부분 구현 | [서버](../../backend/src/main/java/com/wuxiamate/growth/service/SessionRewardPolicy.java)는 순공 분 절사, 1분 미만 제외, 집중률 패널티 우선, 목표 보너스를 처리한다. [정산](../../backend/src/main/java/com/wuxiamate/growth/service/SessionRewardService.java)은 기존 결과를 재사용한다. [화면](../../frontend/src/stores/training.js)의 rewardNote는 패널티와 보너스 금액만 안내하고 기본 배율과 미지급 사유를 구분하지 않는다. 서버 응답이 없을 때 목표 대비 순공 비율과 반올림을 써서 결과가 달라질 수 있다. |
| 6 | FC-TR-110-034 | 예상 수련 내공 | 부분 구현 | [미리보기 API](../../backend/src/main/java/com/wuxiamate/growth/controller/SessionRewardController.java)는 있지만 [수련 중 화면](../../frontend/src/components/yard/SessionBar.vue)에 실시간 예상 내공 +n을 표시하지 않는다. |
| 7 | FC-GR-900-001 | 보상 재판정 | 핵심 미구현 | [DB](../../backend/src/main/resources/db/migration/V6__quest_reward_ledger.sql)는 REWARD_ADJUST 유형을 허용한다. 규칙 변경 시 과거 수련을 재계산해 차액을 기록하는 서비스와 원장 쓰기가 없다. |
| 8 | FC-TR-120-023 | 경지 상승 | 부분 구현 | [퀘스트](../../frontend/src/components/panels/QuestPanel.vue)는 최초 지급에 승급을 알린다. 출관 결과의 rewardDecision.promotion 연출은 없다. 서버는 기존 경지를 유지할 수 있지만 [성장 저장소](../../frontend/src/stores/growth.js)는 내공만으로 다시 계산해 향후 감액 시 강등 표시 위험이 있다. |
| 9 | FC-YD-100-003 | 캐릭터 상태 | 부분 구현 | [상태창](../../frontend/src/components/yard/CharacterStatus.vue)에 입문 일수와 연속 수련일이 없다. 누적 내공은 진행 막대와 접근성 레이블에만 있고 숫자가 상시 보이지 않는다. [연속일 계산](../../frontend/src/stores/journal.js)은 별도로 존재한다. |
| 10 | FC-YD-100-006 | 오늘 얻은 내공 | 구현 확인 | [성장 조회](../../backend/src/main/java/com/wuxiamate/growth/service/GrowthService.java)가 한국 날짜의 원장을 집계한다. 수련은 종료일, 퀘스트는 수령일 기준이다. 수령 후와 새로고침을 모의 API로 확인했다. |
| 11 | FC-ST-110-001 | 내공 획득 내역 | 핵심 미구현 | [성장 API](../../backend/src/main/java/com/wuxiamate/growth/controller/GrowthController.java)는 요약, 보상 API는 단건 조회를 제공한다. 미지급 사유와 재판정 차액을 포함한 최신순 20건 목록 API와 화면이 없다. 미지급 건은 원장에 들어가지 않으므로 수련 판정도 조회해야 한다. |
| 12 | FC-RC-110-007 | 수련록 내공 | 구현 확인 | [회차 펼치기](../../frontend/src/components/panels/RecordSession.vue)와 [상세 카드](../../frontend/src/components/panels/RoundDetail.vue)에 내공 표시가 있다. |
| 13 | FC-YD-100-008 | 초상으로 성장 창 열기 | 부분 구현 | 클릭과 aria-label은 있다. 마우스를 올렸을 때 보이는 ‘무인 성장 보기’ 안내가 없다. |
| 14 | FC-GR-100-002 | 성장 단계 | 규칙 불일치 | [단계 계산](../../frontend/src/lib/growth.js)은 하수·중수·고수 3등분이다. [서버 단계](../../backend/src/main/java/com/wuxiamate/growth/enums/RealmTier.java)도 같은 명칭이다. 명세의 경지 진입 후 30·60·90% 해금과 다르다. 경지별 외형과 실시간 갱신은 적용됐다. |
| 15 | FC-GR-100-003 | 익힌 동작 | 규칙 불일치 | [성장 창](../../frontend/src/components/panels/GrowthPanel.vue)의 play는 얼굴 클릭 시 순환 재생한다. 최근 습득 동작 우선 재생과 습득 기준 수정이 필요하다. 선택 재생과 잠긴 동작 안내는 있다. |
| 16 | FC-GR-100-004 | 다음 경지 실루엣 | 구현 확인 | 다음 외형, 이름, 기준 내공, 영웅담 이동을 제공한다. 최종 경지에서는 해당 영역을 숨긴다. |
| 17 | FC-GR-110-005 | 영웅담 장 보기 | 규칙 불일치 | [7장 구성](../../frontend/src/lib/heroStory.js)의 해금 내공은 0·0·0·334·667·1000·3000이다. 명세는 0·0·300·600·900·1000·3000이다. |
| 18 | FC-GR-110-006 | 다음 장 잠금 | 규칙 불일치 | [잠금 창](../../frontend/src/components/panels/HeroStoryPanel.vue)은 부족량 갱신과 폐관 수련 이동을 지원한다. 3~5장의 잠금과 부족량이 잘못된 단계 기준을 따른다. |
| 19 | FC-YD-100-009 | 날짜와 절기 표시 | 구현 확인 | [현황판](../../frontend/src/components/yard/PlanBoard.vue)에 날짜·요일·시각·절기명·도장·1.5배 안내 및 절기 스타일이 있다. 실제 지급은 별도 항목이다. |
| 20 | FC-TR-120-035 | 절기 1.5배 | 핵심 미구현 | 보상 정책은 v1이다. 한국 종료일 기준 절기 적용, 배율 곱셈, 사유 저장·표시와 재판정이 없다. 퀘스트는 고정량이다. 예를 들어 절기 운기 순공 40분은 명세 60, 현 정책 40이다. |
| 21 | FC-GR-900-007 | 절기 날짜 관리 | 부분 구현 | [태양 황경 계산](../../frontend/src/lib/solarTerms.js)은 프론트에만 있다. 서버의 천문연구원 API 수집, 연도별 저장, 12월 1일 예약, 실패 시 일일 재시도와 대체 판정이 없다. |

## 검증과 해석

- 성장 탭의 기능 ID·상세·완료 표시를 읽고 실제 화면과 저장소, 서버 컨트롤러·서비스, 매퍼와 마이그레이션을 대조했다. 정적 예시 화면은 구현으로 세지 않았다.
- frontend에서 Vitest growth.spec.js와 training.spec.js 17건, Playwright realm-characters.spec.js와 quests.spec.js 10건이 통과했다. 기존 [단계 테스트](../../frontend/src/lib/__tests__/growth.spec.js)는 334·667을 기대하므로 v1.2와 다른 규칙도 통과한다.
- Chrome 모의 API에서 내공 0으로 영웅담을 열면 3/7이 표시되고 다음 장까지 334가 필요했다. 내공 900에서 얼굴을 처음 누르면 검결지 대신 포권례가 재생됐다. growthStage와 realmMotions를 직접 호출해 0·334·667에서 동작이 한 개씩 늘어남을 확인했다.
- 백엔드는 소스와 기존 테스트를 검토했다. 실제 DB 정산 및 외부 API 호출은 실행하지 않았다. 서버 정책 예시는 코드를 기준으로 계산했다.
- 먼저 절기 안내와 지급을 일치시키고 성장 단계 공식을 확정한 뒤 동작과 영웅담을 함께 수정하는 것이 좋다. 재판정과 획득 내역은 차액 기록과 미지급 조회를 함께 설계한다.
