import { expect, test } from '@playwright/test'
import { NOW, enterYard, mockApi, openFromNav, panel } from './support.js'

test.beforeEach(async ({ page }) => {
  await page.clock.install({ time: NOW })
})

test('로그인하지 않았으면 정문으로 보내고 사유를 알려 줘요', async ({ page }) => {
  await mockApi(page, { loggedIn: false })
  await page.goto('/')
  await expect(page).toHaveURL(/\/login\?reason=login-required$/)
  await expect(page.getByRole('heading', { name: '화산에 들다' })).toBeVisible()
  await expect(page.locator('.feedback')).toHaveText('로그인이 필요해요.')
})

test('소셜 로그인으로 콜백을 거쳐 연무장에 들어가요', async ({ page }) => {
  const api = await mockApi(page, { loggedIn: false })
  await page.goto('/login')
  await page.getByRole('button', { name: 'Google로 계속하기' }).click()
  await expect(page).toHaveURL(/^http:\/\/localhost:\d+\/$/)
  await expect(page.locator('.yard-character-identity strong')).toHaveText('청연')
  expect(api.calls.filter((call) => call.type !== 'logout')).toEqual([
    { type: 'authorize', provider: 'google' },
    { type: 'callback', provider: 'google', body: { code: 'test-code', state: 'test-state' } },
  ])
})

test('처음 로그인하면 무호를 정하고 들어가요', async ({ page }) => {
  const api = await mockApi(page, { loggedIn: false, callback: 'SIGNUP_REQUIRED' })
  await page.goto('/login')
  await page.getByRole('button', { name: '카카오로 계속하기' }).click()
  await expect(page.getByRole('heading', { name: '무호를 정하다' })).toBeVisible()
  await expect(page).toHaveURL(/\/auth\/callback\/kakao$/)
  const nickname = page.getByRole('textbox', { name: '무호' })
  await expect(nickname).toHaveValue('매화검수')
  await expect(nickname).toBeFocused()
  await nickname.fill('검')
  await page.getByRole('button', { name: '가입하고 입장' }).click()
  await expect(page.getByRole('alert')).toHaveText('무호를 2~12자로 입력해 주세요.')
  await nickname.fill('운해검객')
  await page.getByRole('button', { name: '가입하고 입장' }).click()
  await expect(page.locator('.yard-character-identity strong')).toHaveText('운해검객')
  expect(api.calls.at(-1)).toEqual({ type: 'signup', body: { nickname: '운해검객' } })
})

test('제공자에서 취소하고 돌아오면 정문에서 알려 줘요', async ({ page }) => {
  await mockApi(page, { loggedIn: false })
  await page.goto('/auth/callback/naver?error=access_denied')
  await expect(page).toHaveURL(/\/login\?reason=oauth-cancelled$/)
  await expect(page.getByRole('alert')).toHaveText('소셜 로그인을 취소했어요.')
})

test('설정에서 로그아웃하면 세션을 끝내고 정문으로 나가요', async ({ page }) => {
  const api = await enterYard(page)
  await openFromNav(page, '설정')
  await expect(panel(page).locator('.settings-identity')).toContainText('청연')
  await panel(page).getByRole('button', { name: '로그아웃' }).click()
  await expect(page).toHaveURL(/\/login\?reason=logged-out$/)
  await expect(page.locator('.feedback')).toHaveText('로그아웃했어요.')
  expect(api.calls.at(-1)).toEqual({ type: 'logout' })
  await page.goto('/')
  await expect(page).toHaveURL(/reason=login-required/)
})

test('로그아웃 요청이 실패하면 설정에 남아 이유를 보여 줘요', async ({ page }) => {
  await enterYard(page)
  await page.route('**/api/auth/logout', (route) =>
    route.fulfill({
      status: 500,
      json: {
        success: false,
        data: null,
        error: { code: 'INTERNAL', message: '잠시 후 다시 시도해 주세요.' },
      },
    }),
  )
  await openFromNav(page, '설정')
  await panel(page).getByRole('button', { name: '로그아웃' }).click()
  await expect(panel(page).locator('#settings-status')).toHaveText('잠시 후 다시 시도해 주세요.')
  await expect(page).toHaveURL(/^http:\/\/localhost:\d+\/$/)
})
