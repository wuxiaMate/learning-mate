# 수련록 기록 수정

`FC-RC-120-005`의 이름, 과목, 시험 값을 서버에 저장한다. 계정 소유권과 종료 상태를 확인하고 화면에서 저장 결과를 다시 조회한다. 수정 이력과 시간·내공 수정 입력은 없다.

MySQL API 테스트에서 다른 계정의 수정은 404, 소유자의 이름 수정은 200, 요청에 순공 필드를 함께 넣어도 기존 순공 42초가 유지되는 것을 확인했다.

## 수정 코드

- [EditTrainingRecordRequest.java](서버/EditTrainingRecordRequest.java.md)
- [TrainingRecordController.java](서버/TrainingRecordController.java.md)
- [TrainingRecordService.java](서버/TrainingRecordService.java.md)
- [TrainingRecordDao.java](서버/TrainingRecordDao.java.md)
- [TrainingRecordDao.xml](서버/TrainingRecordDao.xml.md)
- [records.js](화면/records.js.md)
- [RecordDetailPanel.vue](화면/RecordDetailPanel.vue.md)
- [RoundDetail.vue](화면/RoundDetail.vue.md)
- [RecordEditForm.vue](화면/RecordEditForm.vue.md)
- [TrainingRecordApiTest.java](서버/TrainingRecordApiTest.java.md)
- [FocusDataApiTestSupport.java](서버/FocusDataApiTestSupport.java.md)
