# rooms.js

[원본 파일](../../../frontend/src/api/rooms.js)

방·공지·답변 경로에 답변 등록 및 삭제를 요청한다.

```javascript
export async function createRoomNoticeReply(id, noticeId, text) {
  const response = await client.post(`/rooms/${id}/notices/${noticeId}/replies`, { text })
  return response.data.data
}
```
