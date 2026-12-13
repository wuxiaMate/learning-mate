# rooms-api.js

[원본 파일](../../../frontend/src/api/rooms.js)

비밀번호 없이 현재 멤버의 자리 설정을 서버로 전송한다.

```javascript
export async function updateRoomSeat(id, request, signal) {
  const response = await client.patch(`/rooms/${id}/members/me`, request, { signal })
  return response.data.data
}
```
