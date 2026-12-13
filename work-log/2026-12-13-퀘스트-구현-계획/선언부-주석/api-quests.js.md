# quests.js · 선언부-주석

[원본](../../../frontend/src/api/quests.js) · [작업 기록](../README.md)

quests.js의 검증 또는 표시 흐름을 선언부에서 설명한다. 퀘스트와 수련록·성장 연동 흐름의 선언부 주석 정리에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```javascript
import client from './client'

// 수정 · quests.js의 검증 또는 표시 흐름을 선언부에서 설명한다
/**
 * 1. 취소 신호와 함께 일일·주간 현황 요청 후 응답 본문 반환
 */
export async function getQuests(signal) {
  const { data } = await client.get('/quests', { signal })
  return data.data
}

/**
 * 1. 선정 코드와 기간·목록 버전만 전송해 서버 판정 결과 반환
 */
export async function claimQuest(code, { periodType, periodStart, catalogVersion }) {
  const { data } = await client.post('/quests/' + encodeURIComponent(code) + '/claim', {
    periodType,
    periodStart,
    catalogVersion,
  })
  return data.data
}
```
