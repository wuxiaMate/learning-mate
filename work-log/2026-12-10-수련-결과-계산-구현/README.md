# 수련 결과 계산 구현

FC-TR-900-027의 계산기를 구현했다. 이벤트를 발생 시각과 순번으로 정렬하고, 상태 구간의 경계를 초 단위로 내린 뒤 순공·이탈·판정 불가·일시정지 시간과 이탈 횟수를 계산한다. 활성 세션 조회는 2분 초과 공백을 제외한 서버 누적 순공을 반환한다. 최종 계산 구간과 합계·계산 버전 저장은 출관 트랜잭션에서 호출할 수 있게 준비했다. [수련 API 명세](../../docs/backend/02-focus-session.md)

MySQL을 사용하는 전체 백엔드 검증 81건이 통과했다. 명세의 시간 계산 예시와 동일 시각 이벤트, 공백을 제외한 실제 HTTP 응답, 재계산 시 구간 교체와 calc_version 저장을 확인했다.

## 파일별 코드 설명

- [SessionTimeCalculator.java](시간-계산/SessionTimeCalculator.md)
- [SessionEventService.java](시간-계산/SessionEventService.md)
- [SessionResultService.java](결과-저장/SessionResultService.md)
- [FocusSegmentDao.java](결과-저장/FocusSegmentDao.md)
- [FocusSegmentDao.xml](결과-저장/FocusSegmentDao.xml.md)
- [FocusSessionDao.java](결과-저장/FocusSessionDao.md)
- [FocusSessionDao.xml](결과-저장/FocusSessionDao.xml.md)
- [FocusSessionService.java](진행-중-조회/FocusSessionService.md)
- [FocusSessionServiceImpl.java](진행-중-조회/FocusSessionServiceImpl.md)
- [StartFocusSessionResponse.java](진행-중-조회/StartFocusSessionResponse.md)
- [FocusSessionController.java](진행-중-조회/FocusSessionController.md)
- [SessionTimeCalculatorTest.java](계산-검증/SessionTimeCalculatorTest.md)
- [SessionEventApiTest.java](계산-검증/SessionEventApiTest.md)
- [FocusSessionStartTest.java](계산-검증/FocusSessionStartTest.md)
