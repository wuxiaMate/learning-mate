# rooms-api.js

[원본 파일](../../../frontend/src/api/rooms.js)

공통 클라이언트로 위임 대상 멤버와 화면이 읽은 방 버전을 보낸다.

```javascript
import client from './client'

export async function transferRoomHost(id, memberId, version, signal) { // 추가
  await client.put(`/rooms/${id}/host`, { memberId, version }, { signal })
}
```
