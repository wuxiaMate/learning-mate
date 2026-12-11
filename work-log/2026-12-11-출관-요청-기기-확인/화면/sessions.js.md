# sessions.js

출관 요청 본문에 이 브라우저가 입관에 사용한 기기 UUID를 함께 보낸다. [원본 파일](../../../frontend/src/api/sessions.js)

```javascript
import { version } from '../../package.json'
import client from './client'

// ... 기존 구현 생략
// 수정
export async function endFocusSession(sessionId, endedAt) {
  const response = await client.post(
    '/sessions/' + sessionId + '/end',
    { clientDeviceId: getClientDeviceId(), endedAt },
    { timeout: 10000 },
  )
  return response.data.data
}
```
