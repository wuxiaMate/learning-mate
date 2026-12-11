# rooms-api.js

[원본 파일](../../../frontend/src/api/rooms.js)

인증 쿠키와 공통 HTTP 오류 동작을 재사용해 방 스냅숏을 읽는다.

```javascript
import client from './client'

export async function getRoomSnapshot(id, signal) { // 추가
  const response = await client.get(`/rooms/${id}`, { signal })
  return response.data.data
}
```
