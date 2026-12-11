# 입관 화면 API 연결과 기기 정보 기록

입관 준비 화면을 서버에 연결했다. 응답이 없으면 같은 본문으로 재시도하고, MySQL에 기기 종류와 앱 버전을 저장한다. 프론트 단위 97건, Chrome 수련 8건, MySQL 통합 3건이 통과했다.

## 파일별 코드 설명

- [PreparePanel.vue](입관-화면/PreparePanel.md)
- [training.js](입관-화면/training.js.md)
- [sessions.js](입관-요청/sessions.js.md)
- [errors.js](입관-요청/errors.js.md)
- [StartFocusSessionRequest.java](기기-정보-저장/StartFocusSessionRequest.md)
- [FocusSession.java](기기-정보-저장/FocusSession.md)
- [FocusSessionServiceImpl.java](기기-정보-저장/FocusSessionServiceImpl.md)
- [FocusSessionDao.xml](기기-정보-저장/FocusSessionDao.md)
- [FocusSessionStartTest.java](입관-테스트/FocusSessionStartTest.md)
- [support.js](입관-테스트/support.js.md)
- [training.spec.js](입관-테스트/training.spec.js.md)
