# 수련 자동 종료

`FC-TR-900-018`의 매분 예약 작업과 MySQL ShedLock을 연결했다. 일시정지 1시간 초과는 일시정지 시작 시각에 `PAUSE_TIMEOUT`, 무응답 1시간 초과는 마지막 수신 시각에 `CONNECTION_LOST`로 종료한다. 둘 다 만료됐으면 먼저 만료된 기준을 쓰고, 동률은 일시정지를 우선한다. 세션을 잠근 뒤 만료 여부를 다시 검사하고, 시스템 END 이벤트·결과·보상을 같은 트랜잭션에서 확정한다. Flyway V5에서 예약 작업 잠금 테이블을 생성한다. [수련 API 명세](../../docs/backend/02-focus-session.md)

MySQL 8.4에서 백엔드 114건과 빌드가 통과했다. 종료 시각과 사유, 정확히 1시간인 경계, 조회 뒤 재개된 세션, DB 잠금 중 실행 생략, 반복 실행과 수동 출관 경합을 확인했다. 패키징한 서버도 테스트용 2초 주기로 실제 예약 실행을 두 번 확인했다. 마지막 수신 시각으로 확정한 순공은 125초였고 END·보상 판정·내공 원장은 각각 한 건, 내공은 2만큼만 반영됐다.

## 파일별 코드 설명

- [pom.xml](스케줄러/pom.xml.md)
- [SchedulingConfig.java](스케줄러/SchedulingConfig.java.md)
- [V5__scheduler_lock.sql](스케줄러/V5__scheduler_lock.sql.md)
- [SessionAutoEndJob.java](스케줄러/SessionAutoEndJob.java.md)
- [FocusSessionDao.java](서버/FocusSessionDao.java.md)
- [FocusSessionDao.xml](서버/FocusSessionDao.xml.md)
- [SessionEndService.java](서버/SessionEndService.java.md)
- [application-test.yml](검증/application-test.yml.md)
- [SessionEventApiTest.java](검증/SessionEventApiTest.java.md)
- [BackendApplicationTests.java](검증/BackendApplicationTests.java.md)
