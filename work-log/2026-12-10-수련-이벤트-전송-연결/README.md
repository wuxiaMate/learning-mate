# 수련 이벤트 전송 연결

FC-TR-110-009를 pc-05-session-api에서 구현했다. 서버는 같은 계정·기기의 이벤트를 최대 50개씩 받고, 중복 ID를 건너뛰며 시각과 사유를 검증한다. 세션 잠금으로 순번과 수련 상태를 갱신하고 2분 초과 연결 공백에는 서버 일시정지를 남긴다.

브라우저에서는 30초 하트비트, 일시정지·재개 즉시 전송, 화면 숨김·페이지 종료 keepalive를 연결했다. 응답을 잃으면 저장해 둔 ID를 재사용한다. START는 입관에서 기록하며 END와 결과 확정은 출관 단계에서 수행한다. [이벤트 API 계약](../../docs/backend/02-focus-session.md)

MySQL 입관 및 이벤트 통합 9건과 프론트 단위 97건이 통과했고 빌드에 성공했다. Chrome 수련 13건 중 1건은 재시도에서 통과했다. 실제 Chrome·Spring·MySQL 연결에서 START → PAUSE → FOCUS → PAUSE/HIDDEN이 DB에 순서대로 남는 것을 확인했다.

## 파일별 코드 설명

- [SessionEventsRequest.java](수신-API/SessionEventsRequest.md)
- [FocusSessionController.java](수신-API/FocusSessionController.md)
- [SessionEventService.java](수신-API/SessionEventService.md)
- [ErrorCode.java](수신-API/ErrorCode.md)
- [FocusSessionDao.java](이벤트-저장/FocusSessionDao.md)
- [FocusSessionDao.xml](이벤트-저장/FocusSessionDao.xml.md)
- [SessionEventDao.java](이벤트-저장/SessionEventDao.md)
- [SessionEventDao.xml](이벤트-저장/SessionEventDao.xml.md)
- [SessionEvent.java](이벤트-저장/SessionEvent.md)
- [sessionEvents.js](브라우저-전송/sessionEvents.js.md)
- [errors.js](브라우저-전송/errors.js.md)
- [training.js](브라우저-전송/training.js.md)
- [YardView.vue](브라우저-전송/YardView.md)
- [SessionEventApiTest.java](검증/SessionEventApiTest.md)
- [support.js](검증/support.js.md)
- [training.spec.js](검증/training.spec.js.md)
