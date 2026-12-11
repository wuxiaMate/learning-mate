# training.spec.js

응답을 잃은 뒤 종료 시각 재사용과 재입관, 1초 미만 안내를 확인해요. [원본 파일](../../../frontend/e2e/training.spec.js)

```javascript
// 추가 또는 수정
import { expect, test } from '@playwright/test'
import { enterYard, openFromNav, panel, panelTitle, startTraining } from './support.js'

// … 기존 구현 생략

// 추가 또는 수정
test('출관 응답을 잃으면 새로고침 뒤 같은 시각으로 재시도하고 다시 입관할 수 있어요', async ({
  page,
}) => {
  const api = await enterYard(page, { paused: true })
  let firstEnd
  await page.route('**/api/sessions/*/end', async (route) => {
    if (!firstEnd) {
      firstEnd = route.request().postDataJSON().endedAt
      await route.abort('failed')
      return
    }
    await route.fallback()
  })
  await startTraining(page, { kind: 'breathing', subject: '알고리즘' })
  const firstSession = api.activeSession.id
  await page.clock.fastForward('02:00')
  const bar = page.locator('.session-bar')
  await bar.getByRole('button', { name: '마치기', exact: true }).click()
  const dialog = panel(page)
  await dialog.getByRole('button', { name: '마치기', exact: true }).click()
  await expect(dialog.getByRole('alert')).toHaveText(
    '출관을 확인하지 못했어요. 다시 시도해 주세요.',
  )
  await expect(dialog.getByRole('button', { name: '계속 재기' })).toBeDisabled()

  await page.reload()
  await expect(panelTitle(page)).toHaveText('운기 조식을 마칠까요?')
  await dialog.getByRole('button', { name: '마치기', exact: true }).click()
  await expect(panelTitle(page)).toHaveText('수련 상세')
  expect(api.calls.filter(({ type }) => type === 'end-session')).toEqual([
    { type: 'end-session', sessionId: firstSession, endedAt: firstEnd },
  ])
  expect(api.activeSession).toBeNull()
  await dialog.getByRole('button', { name: '창 닫기' }).click()
  await startTraining(page, { kind: 'breathing', subject: '알고리즘' })
  expect(api.activeSession.id).not.toBe(firstSession)
})

test('1초 미만 수련을 마치면 수련록에 남기지 않아요', async ({ page }) => {
  const api = await enterYard(page, { paused: true })
  await startTraining(page, { kind: 'breathing', subject: '알고리즘' })
  await page.locator('.session-bar').getByRole('button', { name: '마치기', exact: true }).click()
  const dialog = panel(page)
  await dialog.getByRole('button', { name: '마치기', exact: true }).click()
  await expect(dialog.getByText('1초 미만 수련은 수련록에 남기지 않아요.')).toBeVisible()
  expect(api.activeSession).toBeNull()
})

// … 기존 구현 생략
```
