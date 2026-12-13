# quests.js · FC-QT-100-005

[원본](../../../frontend/src/api/quests.js) · [작업 기록](../README.md)

지급액과 회원 ID를 제외한 수령 요청을 전송한다. 수령 재검증과 원장·내공 단일 지급 구현에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```javascript
import client from './client'

export async function getQuests(signal) {
  const { data } = await client.get('/quests', { signal })
  return data.data
}
// 수정 · 지급액과 회원 ID를 제외한 수령 요청을 전송한다

export async function claimQuest(code, { periodType, periodStart, catalogVersion }) {
  const { data } = await client.post('/quests/' + encodeURIComponent(code) + '/claim', {
    periodType,
    periodStart,
    catalogVersion,
  })
  return data.data
}
```
