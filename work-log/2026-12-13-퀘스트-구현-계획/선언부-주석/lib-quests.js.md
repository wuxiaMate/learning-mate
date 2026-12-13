# quests.js · 선언부-주석

[원본](../../../frontend/src/lib/quests.js) · [작업 기록](../README.md)

quests.js의 검증 또는 표시 흐름을 선언부에서 설명한다. 퀘스트와 수련록·성장 연동 흐름의 선언부 주석 정리에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```javascript
// 수정 · quests.js의 검증 또는 표시 흐름을 선언부에서 설명한다
/**
 * 1. 수령 가능과 수령 완료를 합산해 탭 완료 개수 반환
 */
export function completedCount(quests) {
  return quests.filter(({ status }) => status === 'CLAIMABLE' || status === 'CLAIMED').length
}

/**
 * 1. 서버 응답 시각부터 다음 일일 만료까지의 지연 계산, 최소 1초 보장
 */
export function refreshDelay(board) {
  return Math.max(1000, Date.parse(board.daily.expiresAt) - Date.parse(board.serverTime))
}
```
