# quests.js · FC-QT-100-002

[원본](../../../frontend/src/api/quests.js) · [작업 기록](../README.md)

조회 취소가 가능한 클라이언트 요청을 제공한다. 로그인 회원의 일일 퀘스트 4개와 수령 상태 조회에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```javascript
// 추가 · 조회 취소가 가능한 클라이언트 요청을 제공한다
import client from './client'

export async function getQuests(signal) {
  const { data } = await client.get('/quests', { signal })
  return data.data
}
```
