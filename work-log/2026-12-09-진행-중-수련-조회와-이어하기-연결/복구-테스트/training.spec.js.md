# training.spec.js

[원본 파일](../../../frontend/e2e/training.spec.js)

## 역할과 변경 내용

새로고침 타이머 복구, 카메라 거부와 공백, 다른 기기 안내, 로컬 출관 후 복구 차단 및 자동 종료 결과를 검증한다.

## 핵심 코드

```javascript
// 수정 또는 추가
import { expect, test } from '@playwright/test'
import { enterYard, openFromNav, panel, panelTitle, startTraining } from './support.js'

// ... 기존 구현 생략

test('새로고침해도 하던 수련을 일시정지 상태로 되살려요', async ({ page }) => {
  await enterYard(page, { paused: true })
  await startTraining(page, { subject: '알고리즘', minutes: 30 })
  await page.clock.fastForward('07:00')
  await expect(page.locator('#elapsed')).toHaveText('07:00')
  await page.reload()
  await expect(page.locator('main.yard')).toBeVisible()
  await expect(page.locator('main.yard')).not.toHaveClass(/focus-mode/)
  await expect(page.locator('#status-today-duration')).toHaveText('1시간 33분')

  const dialog = panel(page)
  await expect(panelTitle(page)).toHaveText('진행 중인 수련 복구')
  await expect(dialog.locator('#recovery-totals dd').first()).toHaveText('7분')
  await dialog.getByRole('button', { name: '카메라 확인 후 이어하기' }).click()
  await expect(dialog).toBeHidden()
  await expect(page.locator('#elapsed')).toHaveText('07:00')
  await page.clock.fastForward('01:00')
  await expect(page.locator('#elapsed')).toHaveText('08:00')
})

// ... 기존 구현 생략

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
    lastSeenAt: began,
    targetSeconds: null,
    placeCode: 'PLUM',
  }
  await page.reload()
  const dialog = panel(page)
  await expect(dialog.getByRole('heading', { name: '서버에 남은 수련' })).toBeVisible()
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
})

test('입관 중 다른 기기에 먼저 생성된 수련은 안내만 표시해요', async ({ page }) => {
  const api = await enterYard(page)
  await page.route('**/api/sessions', async (route) => {
    api.activeSession = { clientDeviceId: '다른 기기' }
    await route.fallback()
  })
  await page.locator('.training-actions').getByRole('button', { name: '운기 조식' }).click()
  const dialog = panel(page)
  await dialog.getByRole('button', { name: '다음' }).click()
  await dialog.getByRole('button', { name: '카메라 켜기' }).click()
  await dialog.locator('input[name="subject"]').fill('알고리즘')
  await dialog.getByRole('button', { name: '다음' }).click()
  await dialog.getByRole('button', { name: '시작' }).click()
  await expect(dialog.getByRole('status')).toHaveText('다른 기기에서 수련 중이에요.')
  await expect(dialog.getByRole('button', { name: '카메라 확인 후 이어하기' })).toHaveCount(0)
})

test('브라우저에서 이미 마친 수련은 서버에 남아 있어도 다시 시작하지 않아요', async ({ page }) => {
  await enterYard(page, { paused: true })
  await startTraining(page, { kind: 'breathing', subject: '알고리즘' })
  await page.keyboard.press('Escape')
  const dialog = panel(page)
  await dialog.getByRole('button', { name: '마치기', exact: true }).click()
  await expect(panelTitle(page)).toHaveText('수련 상세')
  await page.reload()
  await expect(panelTitle(page)).toHaveText('서버에 남아 있는 수련')
  await expect(dialog.getByRole('status')).toHaveText(
    '이 브라우저에서 마친 수련이 서버에는 아직 진행 중으로 남아 있어요.',
  )
  await expect(dialog.getByRole('button', { name: '카메라 확인 후 이어하기' })).toHaveCount(0)
})

test('저장했던 수련이 자동 종료됐으면 새로고침할 때 서버 결과를 보여 줘요', async ({ page }) => {
  const api = await enterYard(page, { paused: true })
  await startTraining(page, { kind: 'breathing', subject: '알고리즘' })
  api.autoEndedSession = {
    ...api.activeSession,
    focusSeconds: 120,
    endReason: 'CONNECTION_LOST',
  }
  api.activeSession = null
  await page.reload()
  const dialog = panel(page)
  await expect(panelTitle(page)).toHaveText('자동 종료된 수련 결과')
  await expect(dialog.getByText('연결이 오래 끊겨 수련이 자동으로 끝났어요.')).toBeVisible()
  await expect(dialog.getByText('2분', { exact: true })).toBeVisible()
})
```
