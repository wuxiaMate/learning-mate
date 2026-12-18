import { expect, test } from '@playwright/test'
import { enterYard, openFromNav, panel, panelTitle, showStatusBoard } from './support.js'

test('마케팅 수신을 켜고 끄면 저장되고 설정에 다시 들어와도 유지돼요', async ({ page }) => {
  const api = await enterYard(page)
  await openFromNav(page, '설정')
  const control = panel(page).getByRole('switch', { name: '마케팅 수신 동의' })
  await expect(control).toBeEnabled()
  await expect(control).not.toBeChecked()
  await control.check()
  await expect(panel(page).getByText('마케팅 수신에 동의했어요.')).toBeVisible()
  await page.reload()
  await openFromNav(page, '설정')
  await expect(control).toBeChecked()
  await control.uncheck()
  await expect(panel(page).getByText('마케팅 수신 동의를 철회했어요.')).toBeVisible()
  expect(api.calls.filter(({ type }) => type === 'marketing-consent')).toEqual([
    { type: 'marketing-consent', body: { agreed: true, version: '2026-12-07' } },
    { type: 'marketing-consent', body: { agreed: false, version: '2026-12-07' } },
  ])
})

test('마케팅 약관이 바뀌면 선택을 복원하고 새 약관으로 다시 요청해요', async ({ page }) => {
  const api = await enterYard(page)
  await openFromNav(page, '설정')
  const control = panel(page).getByRole('switch', { name: '마케팅 수신 동의' })
  await expect(control).toBeEnabled()

  await page.route(
    '**/api/users/me/marketing-consent',
    (route) => {
      api.marketingConsent = { ...api.marketingConsent, version: '2026-12-08' }
      return route.fulfill({
        status: 409,
        json: { success: false, data: null, error: { code: 'TERMS_VERSION_OUTDATED' } },
      })
    },
    { times: 1 },
  )
  // 거절되면 즉시 체크가 풀리므로 클릭 후 오류와 복원 상태를 확인한다.
  await control.click()
  await expect(
    panel(page).getByText('약관이 바뀌었어요. 바뀐 내용을 확인하고 다시 동의해 주세요.'),
  ).toBeVisible()
  await expect(control).not.toBeChecked()
  await expect(control).toBeEnabled()

  await control.check()
  await expect(panel(page).getByText('마케팅 수신에 동의했어요.')).toBeVisible()
  expect(api.calls.at(-1)).toEqual({
    type: 'marketing-consent',
    body: { agreed: true, version: '2026-12-08' },
  })
})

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
  await showStatusBoard(page)
  await openFromNav(page, '설정')
  const dialog = panel(page)
  await expect(panelTitle(page)).toHaveText('설정')
  await expect(dialog.locator('.settings-group h3')).toHaveText([
    '순공 기준',
    '타임랩스',
    '내 계정',
  ])
  const goal = dialog.getByRole('spinbutton', { name: '하루 순공 목표 (분)' })
  await expect(goal).toHaveValue('120')
  await expect(goal).toHaveAttribute('min', '60')
  await expect(dialog.getByText('집계 시간대')).toHaveCount(0)
  await expect(dialog.getByText('자리 이탈 기준')).toHaveCount(0)
  await expect(dialog.getByText('돌아오면 자동 재개')).toHaveCount(0)
  await expect(dialog.getByText('글자와 버튼을 진하게')).toHaveCount(0)
  await expect(dialog.getByText('전체 화면')).toHaveCount(0)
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
    await showStatusBoard(page)
    await expect(page.locator('#status-today-duration')).toHaveText('1시간 26분')
    await expect(page.locator('#status-goal-notice')).toHaveText('목표까지 34분')
  })
})

test('설정 화면에는 구분선이 없어요', async ({ page }) => {
  await enterYard(page)
  await openFromNav(page, '설정')
  const dialog = panel(page)
  await expect(dialog.locator('.settings-timelapse .settings-row')).toContainText('타임랩스 촬영')
  for (const row of await dialog.locator('.settings-row').all()) {
    await expect(row).toHaveCSS('border-bottom-style', 'none')
  }
  await expect(dialog.locator('.settings-account')).toHaveCSS('border-top-style', 'none')
  await expect(dialog.locator('.marketing-consent')).toHaveCSS('border-top-style', 'none')
})
