# records.js

[records.js](../../../frontend/src/api/records.js)

records에서 수련록 기록 수정을 처리한다.

변경된 구현을 아래에 표시했다.

```javascript
  const { data } = await client.get('/records/' + id, { signal })
  return data.data
}

export async function editRecord(id, fields) {
  const { data } = await client.patch('/records/' + id, fields)
  return data.data
}

export async function getRecordCalendar(month, signal) {
  const { data } = await client.get('/records/calendar', { params: { month }, signal })
  return data.data
}
```
