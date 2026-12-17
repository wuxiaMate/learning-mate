# 지연된 로그인 세션 조회 검사

[원본 frontend/e2e/auth.spec.js](../../../frontend/e2e/auth.spec.js) · [작업 기록](../README.md)

## 역할과 변경 내용

첫 응답을 보류하고 취소한 뒤 다시 열어 초점과 두 번째 창의 안내가 유지되는지 확인한다.

## 핵심 코드

```javascript
// 수정 · 지연된 로그인 세션 조회 검사
import { expect, test } from '@playwright/test'
import { NOW, enterYard, mockApi, openFromNav, panel } from './support.js'
// ... 기존 구현 생략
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
```
