# records.js

[records.js](../../../frontend/src/lib/records.js)

records에서 수련록 월간 달력을 처리한다.

변경된 구현을 아래에 표시했다.

```javascript
// 수련록 화면에서 함께 쓰는 작은 계산이에요.

export function trainingRecord(row) {
  return {
    sessionId: row.id,
    roundNo: row.roundNo,
    name: row.title,
    kind: row.kind,
    subject: row.subjectName ?? '',
    subjectId: row.subjectId,
    exam: row.examId ?? '',
    examName: row.examName,
    startedAt: Date.parse(row.startedAt),
    endedAt: row.endedAt,
    duration: row.focusSeconds * 1000,
    target: row.targetSeconds == null ? null : row.targetSeconds * 1000,
    focusRate: row.focusRate,
    awaySeconds: row.awaySeconds,
    unknownSeconds: row.unknownSeconds,
    pausedSeconds: row.pausedSeconds,
    endReason: row.endReason,
    status: 'ENDED',
  }
}

/** 저장된 이벤트 가운데 시각과 이름이 제대로 있는 것만 써요. */
export function recordEvents(record) {
  return (record?.events ?? []).filter(
    (event) => Number.isFinite(event.time) && typeof event.label === 'string',
```
