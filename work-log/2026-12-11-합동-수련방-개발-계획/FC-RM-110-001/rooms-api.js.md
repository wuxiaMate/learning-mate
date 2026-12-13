# rooms-api.js

[원본 파일](../../../frontend/src/api/rooms.js)

공통 API 클라이언트로 방 생성 요청을 전송하며, 화면이 닫혔을 때 요청을 취소할 수 있다.

```javascript
import client from './client'

export async function createRoom(request, signal) { // 추가
  const response = await client.post('/rooms', request, { signal })
  return response.data.data
}
```
