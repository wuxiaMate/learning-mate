# training.spec.js

카메라 권한이 없는 상황에서 입관, 순공 이어하기, 출관을 거친다. 이 과정에서 카메라 요청이 발생하지 않는지 확인한다. [원본 파일](../../../frontend/e2e/training.spec.js)

```javascript
import { expect, test } from '@playwright/test'

// 추가
test('개발 모드에서 카메라 없이 입관하고 이어서 출관해요', async ({ page }) => {
  const api = await enterYard(page, { paused: true })
  await page.evaluate(() => {
    window.cameraRequests = 0
    navigator.mediaDevices.getUserMedia = () => {
      window.cameraRequests += 1
      return Promise.reject(new DOMException('denied', 'NotAllowedError'))
    }
  })
  const dialog = panel(page)
  const actions = page.locator('.training-actions')
  await actions.getByRole('button', { name: '폐관 수련' }).click()
  await dialog.getByRole('button', { name: '다음' }).click()
  await expect(dialog.getByRole('button', { name: '다음' })).toBeDisabled()
  await selectSubject(page, '알고리즘', dialog)
  await dialog.getByRole('button', { name: '카메라 없이 테스트' }).click()
  await dialog.getByRole('button', { name: '다음' }).click()
  await dialog.getByRole('button', { name: '시작' }).click()
  const bar = page.locator('.session-bar')
  await expect(bar.getByRole('button', { name: '일시정지' })).toBeVisible()
  await page.clock.fastForward('02:00')
  await bar.getByRole('button', { name: '일시정지' }).click()
  await bar.getByRole('button', { name: '연무장' }).click()
  await actions.getByRole('button', { name: '폐관 수련' }).click()
  await dialog.getByRole('button', { name: '카메라 없이 이어하기' }).click()
  await expect(bar.locator('#elapsed')).toHaveText('02:00')
  await bar.getByRole('button', { name: '출관' }).click()
  await dialog.getByRole('button', { name: '출관', exact: true }).click()
  await expect(panelTitle(page)).toHaveText('수련 상세')
  expect(await page.evaluate(() => window.cameraRequests)).toBe(0)
  const start = api.calls.find(({ type }) => type === 'start-session')
  expect(start.body.kind).toBe('SECLUSION')
  expect(api.calls.filter(({ type }) => type === 'end-session')).toHaveLength(1)
})
```
