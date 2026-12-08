import { expect, test } from '@playwright/test'
import { enterYard, openFromNav, panel, panelTitle } from './support.js'

test('입력을 멈추면 무호를 확인하고 저장한 무호를 설정과 연무장에 반영해요', async ({ page }) => {
  const api = await enterYard(page, { paused: true })
  const checked = []
  const saved = []
  await page.route('**/api/users/me/nickname-check', (route) => {
    checked.push([route.request().method(), route.request().postDataJSON()])
    return route.fulfill({ json: { success: true, data: { available: true }, error: null } })
  })
  await page.route('**/api/users/me/nickname', (route) => {
    const body = route.request().postDataJSON()
    saved.push([route.request().method(), body])
    api.user = { ...api.user, nickname: body.nickname }
    return route.fulfill({ json: { success: true, data: api.user, error: null } })
  })

  await openFromNav(page, '설정')
  const dialog = panel(page)
  const nickname = dialog.getByRole('textbox', { name: '새 무호' })
  const change = dialog.getByRole('button', { name: '무호 변경' })
  await nickname.fill('청연')
  await page.clock.runFor(400)
  await expect(change).toBeDisabled()
  expect(checked).toEqual([])

  await nickname.fill('매')
  await page.clock.runFor(400)
  await expect(change).toBeDisabled()
  expect(checked).toEqual([])

  await nickname.fill('매화')
  await page.clock.runFor(200)
  await nickname.fill('  매화검수  ')
  await page.clock.runFor(399)
  expect(checked).toEqual([])
  await page.clock.runFor(1)
  await expect(change).toBeEnabled()
  expect(checked).toEqual([['POST', { nickname: '매화검수' }]])
  await change.click()
  await expect(dialog.getByText('무호를 변경했어요.')).toBeVisible()
  expect(saved).toEqual([['PATCH', { nickname: '매화검수' }]])
  await expect(dialog.locator('.settings-identity strong')).toHaveText('매화검수')
  await expect(page.locator('.yard-character-identity strong')).toHaveText('매화검수')

  await nickname.fill('청운검객')
  await page.clock.runFor(400)
  await change.click()
  await expect(dialog.locator('.settings-identity strong')).toHaveText('청운검객')
})

test('중복 확인 결과와 저장 중 발생한 무호 충돌을 안내해요', async ({ page }) => {
  await enterYard(page, { paused: true })
  await page.route('**/api/users/me/nickname-check', (route) =>
    route.fulfill({
      json: {
        success: true,
        data: { available: route.request().postDataJSON().nickname !== '이미쓴무호' },
        error: null,
      },
    }),
  )
  await page.route('**/api/users/me/nickname', (route) =>
    route.fulfill({
      status: 409,
      json: { success: false, data: null, error: { code: 'NICKNAME_TAKEN' } },
    }),
  )

  await openFromNav(page, '설정')
  const dialog = panel(page)
  const nickname = dialog.getByRole('textbox', { name: '새 무호' })
  const change = dialog.getByRole('button', { name: '무호 변경' })
  const duplicate = dialog.getByText('이미 쓰고 있는 무호예요. 다른 무호를 골라 주세요.')
  await nickname.fill('이미쓴무호')
  await page.clock.runFor(400)
  await expect(duplicate).toBeVisible()
  await expect(change).toBeDisabled()

  await nickname.fill('매화검수')
  await page.clock.runFor(400)
  await change.click()
  await expect(duplicate).toBeVisible()
  await expect(nickname).toHaveValue('매화검수')
  await expect(dialog.locator('.settings-identity strong')).toHaveText('청연')
  await expect(change).toBeDisabled()
})

test('하루 목표를 바꾸면 현황과 통계에 반영되고, 다시 들어와도 남아 있어요', async ({ page }) => {
  const api = await enterYard(page)
  await openFromNav(page, '설정')
  const dialog = panel(page)
  await expect(panelTitle(page)).toHaveText('설정')
  await expect(dialog.locator('.settings-group h3')).toHaveText([
    '순공 기준',
    '자리 이탈',
    '화면',
    '내 계정',
  ])
  const goal = dialog.getByRole('spinbutton', { name: '하루 순공 목표 (분)' })
  await expect(goal).toHaveValue('120')
  await expect(goal).toHaveAttribute('min', '60')
  await expect(dialog.getByText('집계 시간대')).toHaveCount(0)
  await goal.fill('90')
  await dialog.getByRole('button', { name: '적용' }).click()
  await expect(dialog.locator('#settings-status')).toHaveText('적용했어요.')
  await page.keyboard.press('Escape')
  await expect(page.locator('#status-goal-notice')).toHaveText('목표까지 4분')

  await openFromNav(page, '순공 통계')
  await expect(dialog.locator('.stats-goal-note')).toHaveText('하루 목표 1시간 30분')
  const yesterday = dialog.locator('[data-stats-day="2026-12-01"]')
  await expect(yesterday).toHaveAttribute('aria-label', /하루 목표의 73%/)
  await yesterday.click()
  await expect(dialog.locator('.stats-goal-note')).toHaveText('하루 목표 2시간 · 미달성')

  await page.keyboard.press('Escape')
  await openFromNav(page, '설정')
  await goal.fill('60')
  await dialog.getByRole('button', { name: '적용' }).click()
  await expect(dialog.locator('#settings-status')).toHaveText('적용했어요.')
  expect(api.calls.filter(({ type }) => type === 'daily-goal')).toEqual([
    { type: 'daily-goal', goalMinutes: 90 },
    { type: 'daily-goal', goalMinutes: 60 },
  ])

  await page.reload()
  await openFromNav(page, '설정')
  await expect(goal).toHaveValue('60')
})

test.describe('브라우저가 다른 시간대인 경우', () => {
  test.use({ timezoneId: 'America/Los_Angeles' })

  test('한국 날짜로 오늘 순공을 집계해요', async ({ page }) => {
    await enterYard(page)
    await expect(page.locator('#status-today-duration')).toHaveText('1시간 26분')
    await expect(page.locator('#status-goal-notice')).toHaveText('목표까지 34분')
  })
})

test('글자와 버튼을 진하게 하면 연무장에 고대비를 적용해요', async ({ page }) => {
  await enterYard(page)
  await openFromNav(page, '설정')
  const dialog = panel(page)
  await dialog.getByRole('switch', { name: '글자와 버튼을 진하게' }).check()
  await expect(page.locator('main.yard')).not.toHaveClass(/high-contrast/)
  await dialog.getByRole('button', { name: '적용' }).click()
  await expect(page.locator('main.yard')).toHaveClass(/high-contrast/)
})

test('전체 화면 버튼은 지금 상태를 보여 주고 바꿔요', async ({ page }) => {
  await enterYard(page)
  await openFromNav(page, '설정')
  const dialog = panel(page)
  const button = dialog.locator('[data-action="fullscreen"]')
  await expect(button).toHaveText('켜기')
  await expect(button).toHaveAttribute('aria-label', '전체 화면 켜기')
  await button.click()
  await expect
    .poll(async () => {
      const label = (await button.textContent()).trim()
      const status = (await dialog.locator('#settings-status').textContent()).trim()
      return label === '끄기' || status === '전체 화면으로 전환할 수 없어요.'
    })
    .toBe(true)
})
