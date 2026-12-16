# rooms-api.js

[원본 파일](../../../frontend/src/api/rooms.js)

입장 준비 조회와 인증된 방 입장 요청을 제공한다.

```javascript
import client from './client'

export async function joinRoom(id, request, signal) { // 추가
  const response = await client.post(`/rooms/${id}/participations`, request, { signal })
  return response.data.data
}
```
