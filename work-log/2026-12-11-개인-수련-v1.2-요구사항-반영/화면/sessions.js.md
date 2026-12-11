# sessions.js

지정된 다른 기기 수련의 명시적 종료 API를 호출한다. [원본 파일](../../../frontend/src/api/sessions.js)

```javascript
// 추가 또는 수정
  })
  return response.data.data
}

export async function endFocusSessionFromOtherDevice(sessionId) {
  const response = await client.post(
    '/sessions/' + sessionId + '/end-from-other-device',
    { clientDeviceId: getClientDeviceId() },
    { timeout: 10000 },
  )
  return response.data.data
}

export async function endFocusSession(sessionId, endedAt) {
  const response = await client.post(
    '/sessions/' + sessionId + '/end',
    { clientDeviceId: getClientDeviceId(), endedAt },
```
