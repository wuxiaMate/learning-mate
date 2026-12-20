# 소백 API

공용 API 클라이언트로 로그인 세션을 사용하며 취소와 요청 시간 제한을 적용한다.

[원본 파일](../../../frontend/src/api/sobaek.js)

```javascript
// 추가
import client from './client'

/** 로그인 세션으로 안내를 요청하고, 말풍선을 닫으면 호출을 취소한다. */
export async function askSobaek(prompt, signal) {
  const response = await client.post('/sobaek/guide', prompt, { signal, timeout: 30000 })
  return response.data.data
}
```
