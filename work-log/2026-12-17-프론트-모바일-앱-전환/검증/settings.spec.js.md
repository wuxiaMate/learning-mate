# 약관 변경 후 재동의

[원본 frontend/e2e/settings.spec.js](../../../frontend/e2e/settings.spec.js) · [작업 기록](../README.md)

## 역할과 변경 내용

즉시 취소되는 체크 동작에 클릭을 사용하고 거절 안내와 복원, 재요청 내용을 검증한다.

## 핵심 코드

```javascript
// 수정 · 약관 변경 후 재동의
import { expect, test } from '@playwright/test'
import { enterYard, openFromNav, panel, panelTitle } from './support.js'
// ... 기존 구현 생략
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
```
