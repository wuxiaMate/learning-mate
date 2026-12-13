# rooms.js

[원본 파일](../../../frontend/src/api/rooms.js)

검색어를 목록 요청에 포함하고 초대 코드 발급과 초대 방 조회를 공통 API 클라이언트에 연결했다.

## 주요 구현

```javascript
import client from './client'
// 기존 구현 생략
  CODING: '코딩',
  SELF_GROWTH: '자기계발',
}

// 수정
export async function listRooms(category, signal, query = '') {
  const response = await client.get('/rooms', {
// 수정
    params: { category: category || undefined, q: query.trim() || undefined },
    signal,
  })
  return response.data.data
}
// 기존 구현 생략
export async function createRoom(request, signal) {
  const response = await client.post('/rooms', request, { signal })
  return response.data.data
}

export async function roomInvite(id, issue, signal) {
  const response = await client.request({
    url: '/rooms/' + id + '/invite',
    method: issue ? 'post' : 'get',
    signal,
  })
  return response.data.data
}

export async function resolveInvite(code, signal) {
  const response = await client.get('/rooms/invite', { params: { code }, signal })
  return response.data.data
}
```
