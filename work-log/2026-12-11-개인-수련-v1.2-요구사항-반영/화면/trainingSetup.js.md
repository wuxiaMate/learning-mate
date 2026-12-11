# trainingSetup.js

종류별 정상 인증 계정 수련 환경을 읽고 저장한다. [원본 파일](../../../frontend/src/api/trainingSetup.js)

```javascript
// 추가 또는 수정
import client from './client'

export async function getTrainingSetup(kind) {
  const response = await client.get('/users/me/training-setup/' + kind, { timeout: 5000 })
  return response.data.data
}

export async function saveTrainingSetup(kind, data) {
  const response = await client.put('/users/me/training-setup/' + kind, data, { timeout: 5000 })
  return response.data.data
}
```
