import { expect, it } from 'vitest'
import { completedCount, refreshDelay } from '../quests'

it('받은 항목도 완료로 유지한다', () => {
  const rows = ['CLAIMABLE', 'CLAIMED', 'IN_PROGRESS'].map((status) => ({ status }))
  expect(completedCount(rows)).toBe(2)
  rows[0].status = 'CLAIMED'
  expect(completedCount(rows)).toBe(2)
})

it('기기 시계 대신 서버의 자정까지 남은 시간을 쓴다', () => {
  const daily = { expiresAt: '2026-12-06T15:00:00Z' }
  expect(refreshDelay({ daily, serverTime: '2026-12-06T14:59:58Z' })).toBe(2000)
  expect(refreshDelay({ daily, serverTime: daily.expiresAt })).toBe(1000)
})
