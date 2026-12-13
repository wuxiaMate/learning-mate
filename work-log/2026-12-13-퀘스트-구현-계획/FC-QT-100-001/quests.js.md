# quests.js · FC-QT-100-001

[원본](../../../frontend/src/lib/quests.js) · [작업 기록](../README.md)

완료 수와 서버 기준 갱신 지연을 계산한다. 서버 기준 일일·주간 탭과 자정 갱신 연결에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```javascript
// 수정 · 완료 수와 서버 기준 갱신 지연을 계산한다
export function completedCount(quests) {
  return quests.filter(({ status }) => status === 'CLAIMABLE' || status === 'CLAIMED').length
}

export function refreshDelay(board) {
  return Math.max(1000, Date.parse(board.daily.expiresAt) - Date.parse(board.serverTime))
}
```
