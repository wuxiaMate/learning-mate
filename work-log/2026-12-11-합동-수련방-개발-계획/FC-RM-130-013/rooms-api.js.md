# rooms-api.js

[원본 파일](../../../frontend/src/api/rooms.js)

인증된 방 설정 변경을 공통 HTTP 클라이언트로 전송한다.

```javascript
export async function updateRoomSettings(id, settings, signal) {
  await client.patch(`/rooms/${id}`, settings, { signal })
}
```
