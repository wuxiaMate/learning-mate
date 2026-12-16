# records.js · FC-RC-120-005

[원본](../../../frontend/src/lib/records.js) · [작업 기록](../README.md)

서버 메모를 수정 폼에 전달한다. 수련록 메모 작성·변경·삭제 지원에 사용한다.

## 핵심 구현

```javascript
// … 기존 구현 생략
export function trainingRecord(row) {
  return {
    sessionId: row.id,
    roundNo: row.roundNo,
    name: row.title,
// 수정 · 서버 메모를 수정 폼에 전달한다
    note: row.note,
    kind: row.kind,
    subject: row.subjectName ?? '',
    subjectId: row.subjectId,
    exam: row.examId ?? '',
    examName: row.examName,
```
