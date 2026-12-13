# 수련록 조건 검색

`FC-RC-100-003`의 연도·월·과목·시험·수련 방식·이름을 모두 적용한다. 과목 없음과 1년 전체 10일 단위 페이지, 최신순·오래된 순을 지원한다. 우선 날짜별 건수와 순공을 조회하고 선택한 날짜에서 같은 조건의 회차만 조회한다. 월간 달력에도 날짜별 건수와 순공을 보이게 했다.

MySQL 통합 테스트에서 11개 날짜의 10개 단위 페이지, 정렬, 이름·과목 없음·방식의 AND 조회와 다른 달 날짜 거부를 확인했다.

## 수정 코드

- [TrainingRecordSearch.java](서버/TrainingRecordSearch.java.md)
- [TrainingRecord.java](서버/TrainingRecord.java.md)
- [TrainingRecordDao.java](서버/TrainingRecordDao.java.md)
- [TrainingRecordDao.xml](서버/TrainingRecordDao.xml.md)
- [TrainingRecordService.java](서버/TrainingRecordService.java.md)
- [TrainingRecordController.java](서버/TrainingRecordController.java.md)
- [records.js](화면/records.js.md)
- [RecordsPanel.vue](화면/RecordsPanel.vue.md)
- [TrainingRecordApiTest.java](서버/TrainingRecordApiTest.java.md)
