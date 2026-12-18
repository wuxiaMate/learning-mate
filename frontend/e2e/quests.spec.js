import { expect, test } from '@playwright/test'
import { enterYard, openFromNav, panel, showStatusBoard } from './support.js'

test('일일과 주간 완료 수, 모바일 상태, 자정 갱신을 확인해요', async ({ page }) => {
  const api = await enterYard(page, { paused: true })
  await openFromNav(page, '퀘스트')
  const dialog = panel(page)
  await expect(dialog.locator('.quest-count')).toHaveText('2/4 완료')
  await expect(dialog.locator('li progress')).toHaveCount(4)
  await expect(dialog.locator('.quest-summary')).not.toContainText('뽑혀요')
  await expect(dialog.locator('#quest-daily-tab')).toHaveCSS('border-bottom-style', 'solid')
  await dialog.locator('#quest-weekly-tab').click()
  await expect(dialog.locator('#quest-weekly-tab')).toHaveCSS('border-bottom-style', 'solid')
  await expect(dialog.locator('#quest-daily-tab')).not.toHaveCSS('border-bottom-style', 'solid')
  await expect(dialog.locator('li progress')).toHaveCount(15)
  await expect(dialog.locator('.quest-summary')).toContainText('5일 남음')
  await expect(dialog.locator('.quest-summary')).not.toContainText('뽑혀요')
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

test('받기 연속 클릭과 응답 유실 뒤 서버 상태를 다시 읽어요', async ({ page }) => {
  const api = await enterYard(page)
  await openFromNav(page, '퀘스트')
  const dialog = panel(page)
  const button = dialog.locator('.quest-claim')
  await button.evaluate((el) => {
    el.click()
    el.click()
  })
  await expect(dialog.locator('.claimed')).toHaveCount(2)
  await expect(dialog.locator('.quest-count')).toHaveText('2/4 완료')
  expect(api.calls.filter((call) => call.type === 'claim')).toEqual([
    {
      type: 'claim',
      fields: { periodType: 'DAILY', periodStart: '2026-12-02', catalogVersion: 'v1' },
    },
  ])
  await page.route('**/api/quests/*/claim', (route) => {
    api.quests.weekly.quests[0].status = 'CLAIMED'
    return route.abort()
  })
  await dialog.locator('#quest-weekly-tab').click()
  await button.click()
  await expect(dialog.locator('.claimed')).toHaveCount(2)
  await expect(dialog.getByText('수령 결과를 확인해 주세요.')).toBeVisible()
})

test('첫 수령 승급만 알리고 목록 재조회 때는 반복하지 않아요', async ({ page }) => {
  const api = await enterYard(page)
  api.promotion = 'IRYU'
  await openFromNav(page, '퀘스트')
  await panel(page).locator('.quest-claim').click()
  await expect(panel(page).locator('.quest-promotion')).toHaveText('이류 경지에 올랐어요!')
  await page.keyboard.press('Escape')
  await expect(panel(page)).toBeHidden()
  await openFromNav(page, '퀘스트')
  await expect(panel(page).locator('.claimed')).toHaveCount(2)
  await expect(panel(page).locator('.quest-promotion')).toHaveCount(0)
})

test('수령 후와 새로고침 후 캐릭터 내공이 같아요', async ({ page }) => {
  const api = await enterYard(page)
  await showStatusBoard(page)
  api.growth.innerPower = 980
  await openFromNav(page, '퀘스트')
  await panel(page).locator('.quest-claim').click()
  for (let i = 0; i < 2; i++) {
    if (i) await page.reload()
    await expect(page.locator('.today-power')).toHaveText('오늘 내공 20')
    await expect(page.locator('.yard-rank')).toHaveText('이류')
    await expect(page.locator('.yard-rank-note')).toContainText('2000')
    await expect(page.locator('.yard-character-info progress')).toHaveAttribute('value', '1000')
  }
})

test('수령으로 성장 단계와 익힌 동작이 바뀌고 최고 단계도 표시해요', async ({ page }) => {
  const api = await enterYard(page)
  api.growth.innerPower = 880
  await openFromNav(page, '퀘스트')
  await panel(page).locator('.quest-claim').click()
  await expect(page.locator('.yard-stage')).toHaveText('고수')
  await page.keyboard.press('Escape')
  await page.locator('.yard-character-status').click()
  await expect(panel(page).locator('#growth-current')).toContainText('삼류 고수')
  await expect(panel(page).locator('[data-motion]')).toHaveCount(3)
  await expect(panel(page).locator('.growth-next')).toContainText('이류 하수까지 100')
  api.growth.innerPower = 120000
  await page.reload()
  await page.locator('.yard-character-status').click()
  await expect(panel(page).locator('.growth-next')).toContainText('최고 단계')
})

test('이류에 도달하면 영웅담 여섯 번째 쪽을 바로 읽어요', async ({ page }) => {
  const api = await enterYard(page)
  api.growth.innerPower = 980
  await openFromNav(page, '퀘스트')
  await panel(page).locator('.quest-claim').click()
  await expect(page.locator('.yard-rank')).toHaveText('이류')
  await page.keyboard.press('Escape')
  await openFromNav(page, '영웅담')
  await expect(panel(page).locator('.story-heading')).toContainText('6 / 7')
  await expect(panel(page).locator('.story-dots .locked')).toHaveCount(1)
})

test('영웅담이 요구하는 경지까지의 부족량을 표시하고 경계에서 열어요', async ({ page }) => {
  const api = await enterYard(page)
  api.growth.innerPower = 1000
  await page.reload()
  await openFromNav(page, '영웅담')
  await panel(page).locator('[data-story-next]').click()
  await expect(page.locator('.story-lock-dialog')).toContainText('일류 하수에 올라야')
  await expect(page.locator('.story-lock-progress')).toContainText('지금 이류 하수')
  await expect(page.locator('.story-lock-progress')).toContainText('2,000 더')
  api.growth.innerPower = 2999
  await page.evaluate(() => document.dispatchEvent(new Event('visibilitychange')))
  await expect(page.locator('.story-lock-progress')).toContainText('내공 1 더')
  api.growth.innerPower = 3000
  await page.evaluate(() => document.dispatchEvent(new Event('visibilitychange')))
  await expect(page.locator('.story-lock-dialog')).toHaveCount(0)
  await expect(panel(page).locator('.story-heading')).toContainText('7 / 7')
})
