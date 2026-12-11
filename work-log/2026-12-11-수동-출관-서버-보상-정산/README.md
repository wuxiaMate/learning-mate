# 수동 출관 서버 보상 정산

`FC-TR-110-015`의 수동 출관과 `FC-TR-120-022`의 서버 정산을 연결했다. 일반 출관과 같은 계정의 다른 기기 출관 모두 사용자 행을 먼저 잠그고 수련 종료 및 기존 보상 정산을 한 트랜잭션에서 처리한다. 출관 응답의 `reward`에는 지급 판정과 경지 상승 정보가 들어간다. 재시도에서 기존 판정을 사용한다. [API 명세](../../docs/backend/02-focus-session.md)

MySQL 8.4에서 백엔드 111건과 빌드가 통과했다. 운기 조식의 동일 출관 요청을 동시에 보낸 뒤 다시 보내도 HTTP 200의 본문과 보상 조회 결과가 일치했다. DB의 END 이벤트, 보상 판정, 내공 원장은 각각 한 건이며 총 내공은 2만큼만 증가했다. 폐관 목표 5분을 달성한 수련은 6을 지급했고, 1초 미만 수련은 미지급 판정만 저장했다.

## 파일별 코드 설명

- [SessionEndService.java](서버/SessionEndService.java.md)
- [FocusSessionController.java](서버/FocusSessionController.java.md)
- [EndFocusSessionResponse.java](서버/EndFocusSessionResponse.java.md)
- [SessionEventApiTest.java](검증/SessionEventApiTest.java.md)
