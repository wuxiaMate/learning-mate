# rooms.js

[원본 파일](../../../frontend/src/api/rooms.js)

공지 패널에서 취소 가능한 조회 요청을 보낸다.

```javascript
export async function getRoomNotices(id, signal) {
  const response = await client.get(`/rooms/${id}/notices`, { signal })
  return response.data.data
}
```
