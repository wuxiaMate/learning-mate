# 수련록 상세와 기록 보존

`FC-RC-110-004`의 상세에 회차, 시간, 과목·시험, 서버 구간, 상태별 시간, 이벤트, 자동 종료 사유를 표시한다. 목록을 펼칠 때도 서버에서 같은 상세를 조회한다. `FC-RC-110-006`에 따라 개별 수련록 삭제 경로가 없고, 상세 조회는 기존 원본 이벤트를 읽는다. 기존 계정 영구 삭제 정책은 계속 적용된다.

MySQL 8.4에서 Flyway 8개를 적용했다. API 통합 테스트로 한국 날짜 경계, 종료 수련 필터, 타 계정 접근 404, 미로그인 401, 상세 구간과 자동 종료 사유를 확인했다.

## 수정 코드

- [TrainingRecord.java](서버/TrainingRecord.java.md)
- [TrainingRecordDao.java](서버/TrainingRecordDao.java.md)
- [TrainingRecordDao.xml](서버/TrainingRecordDao.xml.md)
- [TrainingRecordService.java](서버/TrainingRecordService.java.md)
- [TrainingRecordController.java](서버/TrainingRecordController.java.md)
- [records.js](화면/records.js.md)
- [records.js](화면/records.js.md)
- [RecordSession.vue](화면/RecordSession.vue.md)
- [RecordDetailPanel.vue](화면/RecordDetailPanel.vue.md)
- [RoundDetail.vue](화면/RoundDetail.vue.md)
- [RecordTimeline.vue](화면/RecordTimeline.vue.md)
- [TrainingRecordApiTest.java](서버/TrainingRecordApiTest.java.md)
