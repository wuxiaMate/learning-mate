# 입관 백엔드 코드 이식

기존 입관 코드를 당시 UUID 인증과 PostgreSQL 스키마에 맞춰 옮겼다. 세션과 START 이벤트를 함께 저장하고 같은 기기의 재시도에는 기존 세션을 반환한다. 당시에는 스키마와 코드 연결을 확인했다.

## 기능별 코드 설명

### 입관 요청과 응답

- [입관 요청과 상태 코드 · FocusSessionController.java](입관-요청과-응답/FocusSessionController.md)
- [입관 요청 필드와 검증 · StartFocusSessionRequest.java](입관-요청과-응답/StartFocusSessionRequest.md)
- [입관 응답과 세션 정보 · StartFocusSessionResponse.java](입관-요청과-응답/StartFocusSessionResponse.md)

### 세션과 이벤트 저장

- [입관 트랜잭션과 재시도 · FocusSessionService.java](세션과-이벤트-저장/FocusSessionService.md)
- [세션 초기화와 DB 매핑 · FocusSession.java](세션과-이벤트-저장/FocusSession.md)
- [첫 START 이벤트 생성 · SessionEvent.java](세션과-이벤트-저장/SessionEvent.md)
- [세션·회차 조회 · FocusSessionRepository.java](세션과-이벤트-저장/FocusSessionRepository.md)
- [이벤트 저장소 · SessionEventRepository.java](세션과-이벤트-저장/SessionEventRepository.md)

### 수련 상태와 이벤트 값

- [폐관 수련과 운기 조식 · SessionKind.java](수련-상태와-이벤트-값/SessionKind.md)
- [수련 종류별 장소 · SessionPlace.java](수련-상태와-이벤트-값/SessionPlace.md)
- [현재 측정 상태 · SessionState.java](수련-상태와-이벤트-값/SessionState.md)
- [세션 진행 상태 · SessionStatus.java](수련-상태와-이벤트-값/SessionStatus.md)
- [이벤트 종류 · EventType.java](수련-상태와-이벤트-값/EventType.md)
- [이벤트 출처 · EventSource.java](수련-상태와-이벤트-값/EventSource.md)
- [판정 불가·일시정지 사유 · EventReason.java](수련-상태와-이벤트-값/EventReason.md)

### 공통 오류 처리

- [진행 중 수련 충돌 · ErrorCode.java](공통-오류-처리/ErrorCode.md)

### 입관 테스트

- [시작 이벤트 단위 테스트 · SessionEventTest.java](입관-테스트/SessionEventTest.md)
