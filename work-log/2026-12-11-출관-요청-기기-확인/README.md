# 출관 요청 기기 확인

`FC-CM-000-012`의 백엔드 출관 경로를 연결했다. 일반 출관은 시작 기기의 `clientDeviceId`가 있어야 하며 다른 기기에는 409를 반환한다. 같은 계정의 다른 기기는 활성 조회 오류에 들어 있는 세션 UUID로 명시적 출관 API를 호출할 수 있다. 이 경로의 종료 시각은 서버에서 정한다. 기존 화면의 일반 출관 요청에 기기 UUID를 추가했다. [API 계약](../../docs/backend/02-focus-session.md)

Java 21·MySQL 8.4 백엔드 테스트 110건, 프론트 단위 테스트 96건과 빌드가 통과했다. 수련 브라우저 테스트는 14건 모두 최종 통과했으며 카메라 미리보기 1건은 재시도에서 통과했다. 다른 계정의 출관을 거절하고, 다른 기기의 명시적 출관을 재시도해도 기존 END가 한 건이며 새 수련이 종료되지 않음을 확인했다.

## 파일별 코드 설명

- [EndFocusSessionRequest.java](서버/EndFocusSessionRequest.java.md)
- [EndFocusSessionFromOtherDeviceRequest.java](서버/EndFocusSessionFromOtherDeviceRequest.java.md)
- [FocusSessionController.java](서버/FocusSessionController.java.md)
- [SessionEndService.java](서버/SessionEndService.java.md)
- [FocusSessionServiceImpl.java](서버/FocusSessionServiceImpl.java.md)
- [sessions.js](화면/sessions.js.md)
- [SessionEventApiTest.java](검증/SessionEventApiTest.java.md)
- [support.js](검증/support.js.md)
- [training.spec.js](검증/training.spec.js.md)
