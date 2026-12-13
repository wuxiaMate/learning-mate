export function completedCount(quests) {
  return quests.filter(({ status }) => status === 'CLAIMABLE' || status === 'CLAIMED').length
}

export function refreshDelay(board) {
  return Math.max(1000, Date.parse(board.daily.expiresAt) - Date.parse(board.serverTime))
}
