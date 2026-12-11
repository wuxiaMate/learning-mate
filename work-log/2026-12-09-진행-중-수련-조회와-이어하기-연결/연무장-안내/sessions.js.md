# sessions.js

[원본 파일](../../../frontend/src/api/sessions.js)

## 역할과 변경 내용

활성 수련 조회에 브라우저 기기 UUID를 보내고, 직전 수련의 자동 종료 결과를 요청한다.

## 핵심 코드

```javascript
// 수정 또는 추가
import { version } from '../../package.json'
import client from './client'

// ... 기존 구현 생략

export async function getActiveFocusSession() {
  const response = await client.get('/sessions/active', {
    params: { clientDeviceId: getClientDeviceId() },
    timeout: 10000,
  })
  return response.data.data
}

export async function getAutoEndedFocusSession(sessionId) {
  const response = await client.get('/sessions/' + sessionId + '/recovery-result', {
    timeout: 10000,
  })
  return response.data.data
}
```
