# rooms-api.js

[원본 파일](../../../frontend/src/api/rooms.js)

활성 입장 종료와 멤버 탈퇴 API에 화면이 가진 식별자를 전달한다.

```javascript
import client from './client'

export async function leaveRoom(id, participationId, signal) { // 추가
  await client.delete(`/rooms/${id}/participations/me`, { params: { participationId }, signal })
}

export async function quitRoom(id, memberId, signal) {
  await client.delete(`/rooms/${id}/members/me`, { params: { memberId }, signal })
}
```
