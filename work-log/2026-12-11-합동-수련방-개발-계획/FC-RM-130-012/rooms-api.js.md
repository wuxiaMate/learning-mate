# rooms-api.js

[원본 파일](../../../frontend/src/api/rooms.js)

공통 API 클라이언트로 커서를 전달해 활동을 읽는다.

```javascript
export async function listRoomActivities(id, beforeId, signal) {
  const response = await client.get(`/rooms/${id}/activities`, { params: { beforeId }, signal })
  return response.data.data
}
```
