# training.spec.js

[원본 파일](../../../frontend/e2e/training.spec.js)

30초 빈 묶음, 연결 실패 시 동일 UUID 재전송, 재개 즉시 전송, 페이지 종료 keepalive를 검증한다.

```javascript
// 수정
import { expect, test } from '@playwright/test'
import { enterYard, openFromNav, panel, panelTitle, startTraining } from './support.js'

// ... 기존 구현 생략

test('수련 이벤트를 즉시 재전송하고 빈 하트비트와 페이지 종료 이벤트를 보내요', async ({
  page,
}) => {
  const api = await enterYard(page, { paused: true })
  await startTraining(page, { kind: 'breathing', subject: '알고리즘' })
  await page.clock.fastForward(30_000)
  const batches = () =>
    api.calls.filter(({ type }) => type === 'session-events').map(({ body }) => body)
  await expect.poll(() => batches().some(({ events }) => !events.length)).toBe(true)

  let lost
  await page.route('**/api/sessions/*/events', async (route) => {
    const body = route.request().postDataJSON()
    if (!lost && body.events[0]?.type === 'PAUSE') {
      lost = body.events[0]
      await route.abort('failed')
      return
    }
    await route.fallback()
  })
  const bar = page.locator('.session-bar')
  await bar.getByRole('button', { name: '일시정지', exact: true }).click()
  await expect(page.getByText('연결이 끊겨 일시정지했어요.')).toBeVisible()
  expect(lost).toMatchObject({ type: 'PAUSE', source: 'USER' })
  await page.evaluate(() => window.dispatchEvent(new Event('online')))
  await expect.poll(() => batches().flatMap(({ events }) => events)).toContainEqual(lost)

  await bar.getByRole('button', { name: '이어서 수련', exact: true }).click()
  await expect
    .poll(() => batches().flatMap(({ events }) => events))
    .toContainEqual(expect.objectContaining({ type: 'FOCUS', source: 'USER' }))
  await page.evaluate(() => {
    const fetch = window.fetch.bind(window)
    window.fetch = (input, options) => {
      if (options?.keepalive && String(input).endsWith('/events')) {
        document.documentElement.dataset.eventKeepalive = 'true'
      }
      return fetch(input, options)
    }
    window.dispatchEvent(new PageTransitionEvent('pagehide'))
  })
  await expect(page.locator('html')).toHaveAttribute('data-event-keepalive', 'true')
  await expect
    .poll(() => batches().flatMap(({ events }) => events))
    .toContainEqual(expect.objectContaining({ type: 'PAUSE', source: 'SYSTEM', reason: 'HIDDEN' }))
})
```
