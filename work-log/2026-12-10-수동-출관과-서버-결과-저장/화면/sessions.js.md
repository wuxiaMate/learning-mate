# sessions.js

세션 UUID와 종료 시각으로 출관 API를 보내요. [원본 파일](../../../frontend/src/api/sessions.js)

```javascript
// 추가 또는 수정
import { version } from '../../package.json'
import client from './client'

const DEVICE_KEY = 'learning-mate-client-device-id'
// … 기존 구현 생략

// 추가 또는 수정
export async function endFocusSession(sessionId, endedAt) {
  const response = await client.post(
    '/sessions/' + sessionId + '/end',
    { endedAt },
    { timeout: 10000 },
  )
// … 기존 구현 생략
```
