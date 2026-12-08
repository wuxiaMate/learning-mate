import { expect, test } from '@playwright/test'

// 실제 Spring 백엔드(local 프로필)와 Vite 프록시로 인증 흐름을 확인해요. /api를 가로채지 않아요.
// 백엔드와 DB를 띄운 뒤: BACKEND_E2E=1 npx playwright test backend-integration
test.skip(!process.env.BACKEND_E2E, 'BACKEND_E2E가 없으면 실제 백엔드 확인을 건너뛰어요.')

test('실제 세션으로 연무장에 들어가고, 로그아웃하면 세션이 끝나요', async ({ page }) => {
  // local 시더가 만드는 계정이라 DB를 다시 만들어도 같은 무호로 들어갈 수 있어요.
  const login = await page.request.post('/api/dev/login', { data: { nickname: '테스트 계정 A' } })
  expect(login.ok()).toBe(true)
  const user = (await login.json()).data

  await page.goto('/')
  await expect(page.locator('main.yard')).toBeVisible()
  await expect(page.locator('.yard-character-identity strong')).toHaveText(user.nickname)

  await page.locator('.side-toggle').click()
  await page.locator('#yard-side').getByRole('button', { name: '설정' }).click()
  await expect(page.locator('.settings-identity strong')).toHaveText(user.nickname)
  await page.locator('#yard-panel').getByRole('button', { name: '로그아웃' }).click()
  await page
    .getByRole('dialog', { name: '로그아웃할까요?' })
    .getByRole('button', { name: '로그아웃' })
    .click()
  await expect(page).toHaveURL(/\/login\?reason=logged-out$/)

  const me = await page.request.get('/api/auth/me')
  expect(me.status()).toBe(401)
  await page.goto('/')
  await expect(page).toHaveURL(/\/login\?reason=login-required$/)
})

test('로그인 버튼은 백엔드가 만든 제공자 인가 주소로 보내요', async ({ page }) => {
  let authorizeUrl
  await page.route('https://accounts.google.com/**', (route) => {
    authorizeUrl = new URL(route.request().url())
    return route.fulfill({ status: 200, contentType: 'text/html', body: '<p>google</p>' })
  })
  await page.goto('/login')
  await page.getByRole('button', { name: 'Google로 계속하기' }).click()
  await expect.poll(() => authorizeUrl?.hostname).toBe('accounts.google.com')
  expect(authorizeUrl.searchParams.get('redirect_uri')).toMatch(/\/auth\/callback\/google$/)
  expect(authorizeUrl.searchParams.get('state')).toBeTruthy()
})

test('위조한 콜백은 백엔드가 거절하고 화면이 사유를 보여 줘요', async ({ page }) => {
  await page.goto('/auth/callback/google?code=forged&state=forged')
  await expect(page.getByText('소셜 로그인을 마치지 못했어요.')).toBeVisible()
  await expect(page.getByRole('alert')).not.toHaveText('')
  await expect(page.getByRole('link', { name: '로그인 화면으로' })).toBeVisible()
  await expect(page).toHaveURL(/\/auth\/callback\/google$/)
})
