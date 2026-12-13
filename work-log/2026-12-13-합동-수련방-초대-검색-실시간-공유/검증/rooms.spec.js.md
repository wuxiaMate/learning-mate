# rooms.spec.js

[원본 파일](../../../frontend/e2e/rooms.spec.js)

서버가 임의 순서로 내려준 다섯 자리와 빈자리 하나를 사용해 상태 우선순위와 순공 내림차순, 시계와 작은 책상 아이콘을 검증한다. 순공 0초인 내 자리에서 영물이 보이고 빈자리에는 영물이 없는지도 확인한다.

## 주요 구현

```javascript
import { expect, test } from '@playwright/test'
import { enterYard, openFromNav, panel, panelTitle } from './support.js'
// 기존 구현 생략
test('랭킹에서 화산파 누적 내공과 이번 주 내공 순위를 봐요', async ({ page }) => {
  await enterYard(page)
  await openFromNav(page, '랭킹')
// 기존 구현 생략
  await dialog.locator('#ranking-week-tab').click()
  await expect(dialog.locator('[data-ranking-mine]')).toHaveText('21위')
  await expect(dialog.locator('.ranking-podium li').nth(1)).toContainText('홍매')
})

test('수련 상태를 먼저 적용하고 같은 상태에서는 오늘 순공이 긴 자리부터 표시한다', async ({
  page,
}) => {
  await enterYard(page)
  const room = {
    id: 'test-sort',
    name: '자리 정렬',
    category: 'CODING',
    capacity: 6,
    goalMinutes: 60,
    memberCount: 5,
    member: true,
  }
  const seats = [
    ['입관전', 'IDLE', 0],
    ['잠시쉼', 'AWAY', 1800],
    ['집중짧음', 'STUDYING', 120],
    ['긴휴식', 'AWAY', 3600],
    ['집중길음', 'STUDYING', 600],
  ].map(([nickname, state, todaySeconds], index) => ({
    id: 'seat-' + index,
    me: index === 0,
    displayMode: 'PET',
    petLook: 'WHITE',
    nickname,
    state,
    todaySeconds,
  }))
  const reply = (route, data) => route.fulfill({ json: { success: true, data } })
  await page.route('**/api/rooms', (route) =>
    reply(route, { rooms: [room], totalCount: 1, activeRoomId: room.id }),
  )
  await page.route('**/api/rooms/test-sort/participations', (route) =>
    reply(route, { entry: { room, member: seats[0] }, displayMode: 'PET' }),
  )
  await page.route('**/api/rooms/test-sort', (route) =>
    reply(route, { room, seats, studyingCount: 2 }),
  )
  await openFromNav(page, '문파')
  const dialog = panel(page)
  await expect(dialog.locator('.room-seat-name')).toHaveText([
    '집중길음',
    '집중짧음',
    '긴휴식',
    '잠시쉼',
    '입관전 (나)',
  ])
  await expect(dialog.locator('.state-studying')).toHaveCount(2)
  await expect(dialog.locator('.state-away .seat-clock')).toHaveCount(2)
  const mine = dialog.locator('[data-seat="me"].state-idle')
  await expect(mine.locator('img.pet-white')).toBeVisible()
  await expect(mine.locator('.seat-desk-badge')).toBeVisible()
  await expect(mine).toContainText('오늘 아직')
  await expect(dialog.locator('[data-seat="empty"] .seat-desk')).toHaveCount(1)
  await expect(dialog.locator('[data-seat="empty"] img')).toHaveCount(0)
})
```
