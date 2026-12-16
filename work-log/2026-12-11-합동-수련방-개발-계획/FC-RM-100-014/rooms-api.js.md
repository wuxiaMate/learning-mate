# 방 목록 API 클라이언트

[rooms.js](../../../frontend/src/api/rooms.js)는 공통 클라이언트에 카테고리를 넘기고 화면 요청을 취소할 수 있게 한다. 서버의 카테고리 코드를 화면 이름으로 매핑한다.

```javascript
import client from './client'

export async function listRooms(category, signal) { // 추가
  const response = await client.get('/rooms', { params: { category: category || undefined }, signal })
  return response.data.data
}
```
