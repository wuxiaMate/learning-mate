# training.spec.js

[원본 파일](../../../frontend/e2e/training.spec.js)

## 역할과 변경 내용

폐관의 전송 값과 연결 오류 후 운기의 동일 본문 재전송을 검증한다.

## 핵심 코드

```javascript
// 수정 또는 추가
import { expect, test } from '@playwright/test'
import { enterYard, openFromNav, panel, panelTitle, startTraining } from './support.js'

// ... 기존 구현 생략

  expect(api.calls.find(({ type }) => type === 'start-session').body).toMatchObject({
    kind: 'SECLUSION',
    placeCode: 'WATERFALL',
    targetSeconds: 1500,
    clientPlatform: 'PC_WEB',
    clientAppVersion: expect.any(String),
  })

// ... 기존 구현 생략

test('입관 응답을 받지 못하면 같은 요청으로 재시도해요', async ({ page }) => {
  const api = await enterYard(page, { paused: true })
  let firstRequest
  await page.route('**/api/sessions', async (route) => {
    if (firstRequest) {
      await route.fallback()
      return
    }
    firstRequest = route.request().postDataJSON()
    await route.abort('failed')
  })

  await page.locator('.training-actions').getByRole('button', { name: '운기 조식' }).click()
  const dialog = panel(page)
  await dialog.getByRole('button', { name: '다음' }).click()
  await dialog.getByRole('button', { name: '카메라 켜기' }).click()
  await dialog.locator('input[name="subject"]').fill('알고리즘')
  await dialog.getByRole('button', { name: '다음' }).click()
  await dialog.getByRole('button', { name: '시작' }).click()
  await expect(dialog.getByRole('alert')).toHaveText(
    '입관을 확인하지 못했어요. 다시 시도해 주세요.',
  )
  await expect(page.locator('main.yard')).not.toHaveClass(/focus-mode/)
  await dialog.getByRole('button', { name: '시작' }).click()
  await expect(page.locator('main.yard')).toHaveClass(/focus-mode/)
  expect(api.calls.find(({ type }) => type === 'start-session').body).toEqual(firstRequest)
  expect(firstRequest).toMatchObject({ kind: 'BREATHING', targetSeconds: null })
})
```
