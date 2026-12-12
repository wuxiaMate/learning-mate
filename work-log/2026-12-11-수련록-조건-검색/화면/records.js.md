# records.js

[records.js](../../../frontend/src/api/records.js)

records에서 수련록 조건 검색을 처리한다.

변경된 구현을 아래에 표시했다.

```javascript
  const { data } = await client.get('/records/calendar', { params: { month }, signal })
  return data.data
}

export async function searchRecordDates(params, signal) {
  const { data } = await client.get('/records/search/dates', { params, signal })
  return data.data
}

export async function searchRecords(params, signal) {
  const { data } = await client.get('/records/search', { params, signal })
  return data.data
}

export async function getRecords(date, signal) {
  const { data } = await client.get('/records', { params: { date }, signal })
  return data.data
}
```
