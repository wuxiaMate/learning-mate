# training.spec.js

서버 순공 120초, 카메라 권한 거부, 새로고침 후 연결 공백 안내, 이어하기 타이머가 2분 3초까지 진행되는지 확인한다. [원본 파일](../../../frontend/e2e/training.spec.js)

```javascript
import { expect, test } from '@playwright/test'
import {
  enterYard,
  openFromNav,
  panel,
  panelTitle,
  selectSubject,
  startTraining,

// ... 기존 구현 생략
// 수정
test('서버의 같은 기기 수련을 로컬 기록 없이 복구하고 오래 끊긴 시간과 카메라 오류를 안내해요', async ({
  page,
}) => {
  const api = await enterYard(page, { paused: true })
  const device = await page.evaluate(() => localStorage.getItem('learning-mate-client-device-id'))
  const began = new Date('2026-12-02T12:00:00+09:00').toISOString()
  api.activeSession = {
    id: '660ab044-0707-430b-b21b-7d1296a5af7f',
    clientDeviceId: device,
    title: '서버에 남은 수련',
    startedAt: began,
    lastSeenAt: new Date('2026-12-02T12:02:00+09:00').toISOString(),
    focusSecondsSoFar: 120,
    targetSeconds: null,
    placeCode: 'PLUM',
  }
  await page.reload()
  const dialog = panel(page)
  await expect(dialog.getByRole('heading', { name: '서버에 남은 수련' })).toBeVisible()
  await expect(dialog.locator('#recovery-totals dd').first()).toHaveText('2분')
  await expect(
    dialog.getByText('2분 넘게 연결되지 않은 시간은 순공에 포함하지 않았어요.'),
  ).toBeVisible()
  await page.evaluate(() => {
    navigator.mediaDevices.getUserMedia = () =>
      Promise.reject(new DOMException('denied', 'NotAllowedError'))
  })
  await dialog.getByRole('button', { name: '카메라 확인 후 이어하기' }).click()
  await expect(dialog.getByRole('alert')).toHaveText(
    '카메라 권한과 연결을 확인한 뒤 다시 시도해 주세요.',
  )
  await expect(page.locator('main.yard')).not.toHaveClass(/focus-mode/)

  // 이전 새로고침에서 저장한 시각이 있어도 서버 공백을 안내해요.
  await page.reload()
  await expect(dialog.locator('#recovery-totals dd').first()).toHaveText('2분')
  await expect(
    dialog.getByText('2분 넘게 연결되지 않은 시간은 순공에 포함하지 않았어요.'),
  ).toBeVisible()
  await dialog.getByRole('button', { name: '카메라 확인 후 이어하기' }).click()
  await expect(page.locator('#elapsed')).toHaveText('02:00')
  await page.clock.runFor(3000)
  await expect(page.locator('#elapsed')).toHaveText('02:03')
})
```
