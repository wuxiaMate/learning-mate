# 진행 중 수련 조회와 이어하기 연결

서버 활성 수련을 조회하고 같은 기기의 카메라 재확인, 다른 기기 안내, 2분 초과 공백 안내와 저장된 자동 종료 결과를 연결했다. MySQL 통합 5건과 Chrome 수련 12건이 통과했다.

## 파일별 코드 설명

- [FocusSessionController.java](서버-조회/FocusSessionController.md)
- [FocusSessionService.java](서버-조회/FocusSessionService.md)
- [FocusSessionServiceImpl.java](서버-조회/FocusSessionServiceImpl.md)
- [FocusSessionDao.java](서버-조회/FocusSessionDao.java.md)
- [FocusSessionDao.xml](서버-조회/FocusSessionDao.md)
- [FocusSession.java](서버-조회/FocusSession.md)
- [StartFocusSessionResponse.java](서버-조회/StartFocusSessionResponse.md)
- [AutoEndedFocusSessionResponse.java](서버-조회/AutoEndedFocusSessionResponse.md)
- [ErrorCode.java](서버-조회/ErrorCode.md)
- [sessions.js](연무장-안내/sessions.js.md)
- [errors.js](연무장-안내/errors.js.md)
- [YardView.vue](연무장-안내/YardView.md)
- [yard.js](연무장-안내/yard.js.md)
- [ScrollPanel.vue](연무장-안내/ScrollPanel.md)
- [PreparePanel.vue](연무장-안내/PreparePanel.md)
- [training.js](수련-복구/training.js.md)
- [RecoveryPanel.vue](수련-복구/RecoveryPanel.md)
- [FocusSessionStartTest.java](복구-테스트/FocusSessionStartTest.md)
- [support.js](복구-테스트/support.js.md)
- [training.spec.js](복구-테스트/training.spec.js.md)
