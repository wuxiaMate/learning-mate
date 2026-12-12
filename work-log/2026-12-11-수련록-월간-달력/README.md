# 수련록 월간 달력

`FC-RC-100-002`의 월간 요약과 날짜별 목록 조회를 연결했다. 로그인한 사용자의 종료 수련을 한국 날짜 기준으로 조회한다. 달을 열면 요약만 조회하고 날짜를 선택하면 해당일 목록을 요청한다. 구간 띠는 수련 상세 커밋에서 같은 서버 데이터를 사용한다.

Java 21 Maven 컴파일, 프론트 단위 테스트 100건, Vite 프로덕션 빌드를 확인했다.

## 수정 코드

- [TrainingRecord.java](서버/TrainingRecord.java.md)
- [TrainingRecordDao.java](서버/TrainingRecordDao.java.md)
- [TrainingRecordDao.xml](서버/TrainingRecordDao.xml.md)
- [TrainingRecordService.java](서버/TrainingRecordService.java.md)
- [TrainingRecordController.java](서버/TrainingRecordController.java.md)
- [records.js](화면/records.js.md)
- [records.js](화면/records.js.md)
- [RecordsPanel.vue](화면/RecordsPanel.vue.md)
- [RecordSession.vue](화면/RecordSession.vue.md)
