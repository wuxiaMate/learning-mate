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

test('처음 로그인하면 약관 동의, 무호, 문파를 정해 들어가요', async ({ page }) => {
  const api = await mockApi(page, { loggedIn: false, callback: 'SIGNUP_REQUIRED' })
  await page.goto('/login')
  await page.getByRole('button', { name: '카카오로 계속하기' }).click()

  // 1단계: 약관 동의
  await expect(page.getByRole('heading', { name: '입문 서약' })).toBeVisible()
  await expect(page).toHaveURL(/\/signup\/terms$/)
  const next = page.getByRole('button', { name: '동의하고 계속' })
  await expect(next).toBeDisabled()

  await page.getByRole('button', { name: '개인정보 수집·이용 보기' }).click()
  const dialog = page.getByRole('dialog', { name: '개인정보 수집·이용' })
  await expect(dialog).toContainText('소셜 계정 식별값')
  await page.keyboard.press('Escape')
  await expect(dialog).toHaveCount(0)

  await page.getByRole('checkbox', { name: '필수 서비스 이용약관에 동의' }).check()
  await page.getByRole('checkbox', { name: '필수 개인정보 수집·이용에 동의' }).check()
  await expect(next).toBeDisabled()
  await page.getByRole('checkbox', { name: '필수 만 14세 이상이에요' }).check()
  await next.click()

  // 2단계: 무호
  await expect(page.getByRole('heading', { name: '무호를 정하다' })).toBeVisible()
  await expect(page).toHaveURL(/\/signup\/profile$/)
  const nickname = page.getByRole('textbox', { name: '무호' })
  await expect(nickname).toHaveValue('매화검수')
  await expect(nickname).toBeFocused()
  await expect(page.locator('.nickname-check')).toHaveText('쓸 수 있어요')
  await nickname.fill('청연')
  await expect(page.locator('.nickname-check')).toHaveText('이미 쓰는 무호예요')
  await nickname.fill('검')
  await page.getByRole('button', { name: '다음' }).click()
  await expect(page.getByRole('alert')).toHaveText('무호를 2~12자로 입력해 주세요.')
  await nickname.fill('운해검객')
  await page.getByRole('button', { name: '다음' }).click()

  // 3단계: 문파
  await expect(page.getByRole('heading', { name: '문파를 정하다' })).toBeVisible()
  await expect(page).toHaveURL(/\/signup\/sect$/)
  await expect(page.getByRole('radio', { name: /화산파/ })).toBeChecked()
  await expect(page.getByRole('radio', { name: /무당파/ })).toBeDisabled()
  await expect(page.getByRole('radio', { name: /아미파/ })).toBeDisabled()
  await page.getByRole('button', { name: '가입하고 입장' }).click()
  const yardNickname = page.locator('.yard-character-identity strong')
  await expect(yardNickname).toHaveText('운해검객')
  expect(await yardNickname.evaluate((element) => element.scrollWidth <= element.clientWidth)).toBe(
    true,
  )

  expect(api.calls.find((call) => call.type === 'terms').body).toEqual({
    agreements: [
      { type: 'SERVICE', version: '2026-12-07', agreed: true },
      { type: 'PRIVACY', version: '2026-12-07', agreed: true },
      { type: 'AGE_14', version: '2026-12-07', agreed: true },
      { type: 'MARKETING', version: '2026-12-07', agreed: false },
    ],
  })
  expect(api.calls.at(-1)).toEqual({
    type: 'signup',
    body: { nickname: '운해검객', sect: 'HWASAN' },
  })
})

test('개인정보 처리방침은 로그인 없이 볼 수 있어요', async ({ page }) => {
  await mockApi(page, { loggedIn: false })
  await page.goto('/policies/privacy')
  await expect(page.getByRole('heading', { level: 1, name: '개인정보 처리방침' })).toBeVisible()
  await expect(
    page.getByRole('heading', { level: 2, name: '1. 개인정보의 처리 목적' }),
  ).toBeVisible()
})

test('제공자에서 취소하고 돌아오면 정문에서 알려 줘요', async ({ page }) => {
  await mockApi(page, { loggedIn: false })
  await page.goto('/auth/callback/naver?error=access_denied')
  await expect(page).toHaveURL(/\/login\?reason=oauth-cancelled$/)
  await expect(page.getByRole('alert')).toHaveText('소셜 로그인을 취소했어요.')
})

test('로그아웃 확인을 취소하면 설정에 남고 확인하면 정문으로 나가요', async ({ page }) => {
  const api = await enterYard(page)
  await openFromNav(page, '설정')
  await expect(panel(page).locator('.settings-identity')).toContainText('청연')
  const logout = panel(page).getByRole('button', { name: '로그아웃', exact: true })
  await logout.click()
  const confirm = page.getByRole('dialog', { name: '로그아웃할까요?' })
  await expect(confirm.getByRole('button', { name: '취소' })).toBeFocused()
  await page.keyboard.press('Escape')
  await expect(confirm).toBeHidden()
  await expect(logout).toBeFocused()
  await logout.click()
  await confirm.getByRole('button', { name: '취소' }).click()
  await expect(confirm).toBeHidden()
  await expect(panel(page)).toBeVisible()
  expect(api.calls.filter(({ type }) => type === 'logout')).toEqual([])

  await logout.click()
  await confirm.getByRole('button', { name: '로그아웃' }).click()
  await expect(page).toHaveURL(/\/login\?reason=logged-out$/)
  await expect(page.locator('.feedback')).toHaveText('로그아웃했어요.')
  expect(api.calls.at(-1)).toEqual({ type: 'logout' })
  await page.goto('/')
  await expect(page).toHaveURL(/reason=login-required/)
})

test('회원 탈퇴 확인에서 멤버십 종료를 안내하고 정문으로 돌아와요', async ({ page }) => {
  await enterYard(page)
  await page.route('**/api/users/me', (route) => {
    expect(route.request().method()).toBe('DELETE')
    return route.fulfill({ status: 204 })
  })
  await openFromNav(page, '설정')
  await panel(page).getByRole('button', { name: '회원 탈퇴', exact: true }).click()
  const confirm = page.getByRole('dialog', { name: '회원 탈퇴를 신청할까요?' })
  await expect(confirm.getByText(/모든 합동 수련방의 멤버십이 종료돼요/)).toBeVisible()
  const [withdrawal] = await Promise.all([
    page.waitForRequest(
      (request) => request.method() === 'DELETE' && request.url().endsWith('/api/users/me'),
    ),
    confirm.getByRole('button', { name: '탈퇴 신청' }).click(),
  ])
  expect(withdrawal.url()).toContain('/api/users/me')
  await expect(page).toHaveURL(/\/login\?reason=logged-out$/)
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
  const confirm = page.getByRole('dialog', { name: '로그아웃할까요?' })
  await confirm.getByRole('button', { name: '로그아웃' }).click()
  await expect(confirm.getByRole('alert')).toHaveText('잠시 후 다시 시도해 주세요.')
  await expect(confirm.getByRole('button', { name: '로그아웃' })).toBeEnabled()
  await expect(page).toHaveURL(/^http:\/\/localhost:\d+\/$/)
})

test('수련 확인 중 취소하고 다시 연 로그아웃 창은 이전 응답을 무시한다', async ({ page }) => {
  await enterYard(page)
  await openFromNav(page, '설정')
  const logout = panel(page).getByRole('button', { name: '로그아웃', exact: true })
  const confirm = page.getByRole('dialog', { name: '로그아웃할까요?' })
  let release
  const held = new Promise((resolve) => {
    release = resolve
  })
  const active = /\/api\/sessions\/active\?/
  await page.route(
    active,
    async (route) => {
      await held
      await route.fulfill({ json: { success: true, data: { id: 'old-session' } } })
    },
    { times: 1 },
  )
  const first = page.waitForRequest(active)
  await logout.click()
  await first
  await page.keyboard.press('Escape')
  await expect(logout).toBeFocused()
  await logout.click()
  const action = confirm.getByRole('button', { name: '로그아웃', exact: true })
  await expect(action).toBeEnabled()
  const late = page.waitForResponse(active)
  release()
  await (await late).finished()
  await expect(action).toBeEnabled()
  await expect(confirm.getByText('수련 중에는 출관한 뒤 로그아웃할 수 있어요.')).toHaveCount(0)
  await confirm.getByRole('button', { name: '취소' }).click()
  await expect(logout).toBeFocused()
})
