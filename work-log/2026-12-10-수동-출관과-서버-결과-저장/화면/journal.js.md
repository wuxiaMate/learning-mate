# journal.js

1초 미만으로 폐기된 수련을 건너뛰고 같은 서버 세션의 수련록 중복 저장을 막아요. [원본 파일](../../../frontend/src/stores/journal.js)

```javascript
// 추가 또는 수정
  function addRecord(record) {
    if (record.status === 'DISCARDED' || (record.duration < 1000 && record.status !== 'ENDED')) {
      return true
    }
    if (
      records.includes(record) ||
      (record.sessionId && records.some((entry) => entry.sessionId === record.sessionId))
    ) {
      return save()
    }
    if (record.exam) record.examName = examName(record.exam, record.examName)
    records.push(record)
    if (!save()) {
      records.pop()
      return false
    }
    return true
  }

  /**
// … 기존 구현 생략
```
