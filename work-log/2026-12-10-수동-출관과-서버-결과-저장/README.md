# 수동 출관과 서버 결과 저장

`FC-TR-110-015`의 수동 출관을 연결했다. 화면에서 대기 중인 이벤트를 전송한 뒤 종료 시각을 서버에 보낸다. 서버는 `END`와 시간 합계, 세션 상태를 한 트랜잭션에서 확정한다. 종료 응답을 받지 못하면 브라우저는 저장해 둔 종료 시각으로 재시도한다. 실제 경과가 1초 미만인 수련은 `DISCARDED`로 처리한다. [수련 API 명세](../../docs/backend/02-focus-session.md)

Java 21·MySQL 8.4에서 백엔드 84건, 프론트 단위 테스트 97건과 브라우저 테스트 16건이 통과했다. 프론트 빌드도 통과했다. 실제 Chrome·Spring·MySQL로 첫 출관 저장 직후 브라우저 응답만 끊어 보고, 새로고침 후 같은 시각과 결과의 HTTP 200, DB의 `END` 한 건과 계산 버전 1, 같은 계정 재입관 HTTP 201을 확인했다.

## 파일별 코드 설명

- [EndFocusSessionRequest.java](서버/EndFocusSessionRequest.java.md)
- [EndFocusSessionResponse.java](서버/EndFocusSessionResponse.java.md)
- [SessionEndService.java](서버/SessionEndService.java.md)
- [FocusSessionController.java](서버/FocusSessionController.java.md)
- [FocusSession.java](서버/FocusSession.java.md)
- [FocusSessionDao.java](서버/FocusSessionDao.java.md)
- [FocusSessionDao.xml](서버/FocusSessionDao.xml.md)
- [sessions.js](화면/sessions.js.md)
- [sessionEvents.js](화면/sessionEvents.js.md)
- [training.js](화면/training.js.md)
- [journal.js](화면/journal.js.md)
- [yard.js](화면/yard.js.md)
- [EndPanel.vue](화면/EndPanel.vue.md)
- [RecordDetailPanel.vue](화면/RecordDetailPanel.vue.md)
- [RecoveryPanel.vue](화면/RecoveryPanel.vue.md)
- [ScrollPanel.vue](화면/ScrollPanel.vue.md)
- [SessionEventApiTest.java](검증/SessionEventApiTest.java.md)
- [support.js](검증/support.js.md)
- [training.spec.js](검증/training.spec.js.md)
