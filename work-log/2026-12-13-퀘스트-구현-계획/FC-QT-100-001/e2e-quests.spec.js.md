# quests.spec.js · FC-QT-100-001

[원본](../../../frontend/e2e/quests.spec.js) · [작업 기록](../README.md)

탭별 완료 수와 서버 기준 갱신을 검증한다. 서버 기준 일일·주간 탭과 자정 갱신 연결에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```javascript
// 추가 · 탭별 완료 수와 서버 기준 갱신을 검증한다
import { expect, test } from '@playwright/test'
import { enterYard, openFromNav, panel } from './support.js'

test('일일과 주간 완료 수, 모바일 상태, 자정 갱신을 확인해요', async ({ page }) => {
  const api = await enterYard(page, { paused: true })
  await openFromNav(page, '퀘스트')
  const dialog = panel(page)
  await expect(dialog.locator('.quest-count')).toHaveText('2/4 완료')
  await expect(dialog.locator('li progress')).toHaveCount(4)
  await dialog.locator('#quest-weekly-tab').click()
  await expect(dialog.locator('li progress')).toHaveCount(15)
  await expect(dialog.locator('.quest-summary')).toContainText('5일 남음')
  await expect(dialog.getByText('받음', { exact: true })).toBeVisible()
  await page.setViewportSize({ width: 390, height: 844 })
  await expect(dialog.getByText('진행 중', { exact: true }).first()).toBeVisible()
  expect(
    await dialog.locator('.quest-list').evaluate((el) => el.scrollWidth <= el.clientWidth),
  ).toBe(true)
  api.quests.daily.quests[0].title = '새로 뽑힌 퀘스트'
  await page.clock.fastForward(61000)
  await expect
    .poll(() => api.calls.filter((call) => call.type === 'quests').length)
    .toBeGreaterThan(1)
  await expect(dialog.locator('.quest-count')).toHaveText('2/15 완료')
  await dialog.locator('#quest-daily-tab').click()
  await expect(dialog.getByText('새로 뽑힌 퀘스트')).toBeVisible()
})

test('목록 조회 실패 후 재시도해요', async ({ page }) => {
  await enterYard(page)
  await page.route('**/api/quests', (route) => route.abort(), { times: 1 })
  await openFromNav(page, '퀘스트')
  await panel(page).getByRole('button', { name: '다시 시도' }).click()
  await expect(panel(page).locator('li progress')).toHaveCount(4)
})
```
