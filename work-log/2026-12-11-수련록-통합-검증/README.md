# 수련록 통합 검증

달력에서 날짜를 고르면 서버 수련을 조회한다. 검색 결과와 달력에서 상세를 열었다 돌아오면 선택과 초점을 복원한다. 상세에는 확정된 구간과 보상을 표시하고, 방금 출관한 화면의 계획 안내는 기존 흐름으로 유지했다. 서버에 저장된 종료 수련을 조회하며 브라우저에만 있는 예시 기록은 조회 대상에서 빠진다.

## 검증 결과

- Java 21 · MySQL 8.4 Maven 테스트 133건 통과. Flyway V1~V8과 한국 날짜 경계, 검색·페이징, 소유권, 순공 보호, 입관 과목·시험 저장을 확인했다.
- 프론트 Vitest 100건 통과. Vite 프로덕션 빌드 성공.
- Chrome Playwright 수련록·수련·과목·시험 27건 통과. 모의 API로 날짜별 지연 조회, 상세, 수정, 검색, 기존 출관 흐름을 검증했다.
- 기능명세서 수련 탭 완료 표시 23건과 AI 관련 공란 5건을 다시 확인했다.

## 기능별 기록

- [수련 탭 완료 표시](../2026-12-11-수련-구현-완료-표시/README.md)
- [월간 달력](../2026-12-11-수련록-월간-달력/README.md)
- [상세와 기록 보존](../2026-12-11-수련록-서버-상세와-기록-보존/README.md)
- [조건 검색](../2026-12-11-수련록-조건-검색/README.md)
- [기록 수정](../2026-12-11-수련록-기록-수정/README.md)
- [입관 과목·시험 저장](../2026-12-11-입관-과목과-시험-서버-저장/README.md)

## 수정 코드

- [TrainingRecord.java](서버/TrainingRecord.java.md)
- [TrainingRecordDao.xml](서버/TrainingRecordDao.xml.md)
- [records.js](화면/records.js.md)
- [RecordTimeline.vue](화면/RecordTimeline.vue.md)
- [RecordDetailPanel.vue](화면/RecordDetailPanel.vue.md)
- [RecordSession.vue](화면/RecordSession.vue.md)
- [RecordsPanel.vue](화면/RecordsPanel.vue.md)
- [RoundDetail.vue](화면/RoundDetail.vue.md)
- [support.js](화면/support.js.md)
- [exams.spec.js](화면/exams.spec.js.md)
- [subjects.spec.js](화면/subjects.spec.js.md)
- [record-fixtures.js](화면/record-fixtures.js.md)
- [records.spec.js](화면/records.spec.js.md)
- [RecordEditForm.vue](화면/RecordEditForm.vue.md)
