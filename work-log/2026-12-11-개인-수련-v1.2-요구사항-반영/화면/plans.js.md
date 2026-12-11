# plans.js

종료 결과에서 다음 계획과 연결된 계획을 조회한다. [원본 파일](../../../frontend/src/api/plans.js)

```javascript
// 추가 또는 수정
import client from './client'

export async function getPlan(id, signal) {
  const response = await client.get('/plans/' + id, { signal })
  return response.data.data
}

export async function getNextPlan(after, signal) {
  const response = await client.get('/plans/next', { params: { after }, signal })
  return response.data.data
}

export async function getSchedule(from, to, signal) {
  const response = await client.get('/plans/schedule', { params: { from, to }, signal })
  return response.data.data
}
```
