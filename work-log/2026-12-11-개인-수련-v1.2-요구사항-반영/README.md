# 개인 수련 v1.2 요구사항 반영

## 작업 범위

기능명세서 v1.2의 RQ-TR-001~005와 RQ-SC-005에 개인 수련 준비, 진행, 복구, 종료, 화면 및 일정 연동을 반영했다. MediaPipe·YOLO를 이용한 판정과 자동 복귀는 이번 범위에서 제외했다.

## 작업 내용

| 요구사항 | 변경 내용 |
| --- | --- |
| RQ-TR-001 | 폐관 수련과 운기 조식의 환경을 계정과 모드별로 서버에 저장한다. 폐관 카메라 선택은 해당 브라우저에 저장한다. 기존 입관 재시도 처리를 사용한다. |
| RQ-TR-002 | 목표 달성 후에도 순공을 측정하고, 카메라 연결이 끊기면 타이머를 멈춘 뒤 재연결을 안내한다. 가시성 및 네트워크 복구 시 서버 이벤트와 상태를 반영한다. |
| RQ-TR-003 | 같은 기기에서는 저장된 순공을 이어받고, 다른 기기에서는 별도 확인 뒤 기존 수련을 출관할 수 있다. |
| RQ-TR-004 | 수동·자동 출관 결과를 수련 상세에 반영한다. 수련 중 로그아웃과 회원 탈퇴에서 수련을 먼저 서버에 정산한다. |
| RQ-TR-005 | 현재 상태, 목표까지 남은 시간과 초과 순공을 표시하고 버튼과 F 키로 몰입 보기를 전환한다. |
| RQ-SC-005 | 실제 수련 시간과 겹친 계획을 연쇄 이동하고, 확정된 이동 건수를 같은 출관의 재시도에도 반환한다. 수련 상세에서 계획 대비 순공과 다음 계획을 확인한다. |

## 검증 결과

- Java 21 및 MySQL 8.4에서 백엔드 Maven 검증 117건 통과. 모드별 수련 환경 저장, 자정을 넘는 계획 이동, 탈퇴 시 활성 수련 종료, 자동 종료 경쟁 및 보상 재시도를 검증했다.
- 프론트엔드 Vitest 97건 및 프로덕션 빌드 통과.
- Playwright의 수련·일정 테스트 27건 통과. Chrome 가상 카메라와 모의 API로 목표 초과, 복구, 다른 기기 출관, 로그아웃, 수련록 및 일정을 검증했다.
- 실제 Spring API와 MySQL 8.4를 연결한 Chrome에서도 입관 201, 이어하기 후 카메라 연결 유지, 몰입 보기, 출관 200, 수련 상세, 서버 환경 저장을 확인했다. 카메라는 Chrome 가상 장치를 사용했다.

## 파일별 코드 설명

- [FocusSessionController.java](서버/FocusSessionController.java.md)
- [FocusSessionDao.java](서버/FocusSessionDao.java.md)
- [FocusSession.java](서버/FocusSession.java.md)
- [AutoEndedFocusSessionResponse.java](서버/AutoEndedFocusSessionResponse.java.md)
- [EndFocusSessionResponse.java](서버/EndFocusSessionResponse.java.md)
- [SessionEndService.java](서버/SessionEndService.java.md)
- [SessionRewardService.java](서버/SessionRewardService.java.md)
- [PlanController.java](서버/PlanController.java.md)
- [PlanDao.java](서버/PlanDao.java.md)
- [PlanService.java](서버/PlanService.java.md)
- [PlanServiceImpl.java](서버/PlanServiceImpl.java.md)
- [PlanShiftService.java](서버/PlanShiftService.java.md)
- [UserController.java](서버/UserController.java.md)
- [UserDao.java](서버/UserDao.java.md)
- [UserSettingsDao.java](서버/UserSettingsDao.java.md)
- [TrainingSetupRequest.java](서버/TrainingSetupRequest.java.md)
- [TrainingSetupService.java](서버/TrainingSetupService.java.md)
- [UserService.java](서버/UserService.java.md)
- [UserServiceImpl.java](서버/UserServiceImpl.java.md)
- [V6__session_pushed_plan_count.sql](서버/V6__session_pushed_plan_count.sql.md)
- [FocusSessionDao.xml](서버/FocusSessionDao.xml.md)
- [PlanDao.xml](서버/PlanDao.xml.md)
- [UserDao.xml](서버/UserDao.xml.md)
- [UserSettingsDao.xml](서버/UserSettingsDao.xml.md)
- [SessionEventApiTest.java](검증/SessionEventApiTest.java.md)
- [plan-fixtures.js](검증/plan-fixtures.js.md)
- [support.js](검증/support.js.md)
- [training.spec.js](검증/training.spec.js.md)
- [plans.js](화면/plans.js.md)
- [sessions.js](화면/sessions.js.md)
- [trainingSetup.js](화면/trainingSetup.js.md)
- [users.js](화면/users.js.md)
- [training-yard.css](화면/training-yard.css.md)
- [PreparePanel.vue](화면/PreparePanel.vue.md)
- [RecordDetailPanel.vue](화면/RecordDetailPanel.vue.md)
- [RecordsPanel.vue](화면/RecordsPanel.vue.md)
- [RecoveryPanel.vue](화면/RecoveryPanel.vue.md)
- [RoundDetail.vue](화면/RoundDetail.vue.md)
- [SettingsPanel.vue](화면/SettingsPanel.vue.md)
- [ScrollPanel.vue](화면/ScrollPanel.vue.md)
- [SessionBar.vue](화면/SessionBar.vue.md)
- [training.spec.js](검증/training.store.spec.js.md)
- [training.js](화면/training.js.md)
- [yard.js](화면/yard.js.md)
- [YardView.vue](화면/YardView.vue.md)
