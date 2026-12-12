# rooms.js

[원본 파일](../../../frontend/src/api/rooms.js)

방장 공지 변경 요청에 공지 ID와 필요 시 조회한 버전을 전달한다.

```javascript
export async function updateRoomNoticePin(id, noticeId, pinned, version) {
  const response = await client.patch(`/rooms/${id}/notices/${noticeId}`, { pinned, version })
  return response.data.data
}
```
