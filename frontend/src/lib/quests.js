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
