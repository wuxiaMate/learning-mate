# 두 계정 실시간 연동

[원본 frontend/e2e/room-live.spec.js](../../../frontend/e2e/room-live.spec.js) · [작업 기록](../README.md)

## 역할과 변경 내용

실제 제어 소켓 단절 뒤 영상 구독이 복구되는지 확인한다. 뒤로가기와 퇴장을 구분하고 카메라 트랙 해제도 검증한다.

## 핵심 코드

```javascript
// 수정 · 두 계정 실시간 연동
import { randomUUID } from 'node:crypto'
import { expect, test } from '@playwright/test'
import { openFromNav, panel } from './support.js'

// 로컬 테스트 DB와 실제 Spring 서버를 연결한 경우에만 실행한다.
test.skip(process.env.ROOM_LIVE_TEST !== '1', '별도 테스트 DB와 로컬 로그인 필요')
const liveKitEnabled = process.env.ROOM_MEDIA_LIVEKIT_TEST === '1'
// ... 기존 구현 생략
test('초대로 참여한 B의 영상·순공과 방장 A의 공지를 두 브라우저에서 공유한다', async ({
  browser,
  page: a,
  baseURL,
}) => {
  test.setTimeout(90000)
  expect(new URL(baseURL).hostname).toMatch(/^(127[.]0[.]0[.]1|localhost)$/)
  const b = await browser.newPage({
    baseURL,
    permissions: ['camera'],
    viewport: { width: 360, height: 740 },
    isMobile: true,
    hasTouch: true,
  })
  // 실제 연결 중 수련방 제어 소켓만 끊어 재접속과 구독 복원을 확인한다.
  await a.addInitScript(() => {
    window.WebSocket = class extends WebSocket {
      constructor(...args) {
        super(...args)
        if (new URL(this.url).pathname === '/api/room-socket') window.roomSocket = this
      }
    }
  })
  const clientDeviceId = randomUUID()
  const title = '합동검증' + randomUUID().slice(0, 6)
  const button = (page, name) => panel(page).getByRole('button', { name, exact: true })
  const remote = panel(a).locator('[data-seat="member"]')
// ... 기존 구현 생략
  try {
// ... 기존 구현 생략
    await expect(panel(a).locator('[data-seat="me"] video')).toHaveCount(0)
    await a.evaluate(() => window.roomSocket.close())
    const reconnect = panel(a).getByText('연결이 끊겼어요. 수련방에 다시 연결하는 중이에요.')
    await expect(reconnect).toBeVisible()
    await expect(reconnect).toBeHidden()
    await expect
      .poll(() => remote.locator('video').evaluateAll((items) => items[0]?.videoWidth ?? 0), {
        timeout: 15000,
      })
      .toBeGreaterThan(0)
    await a.goBack()
    await expect(panel(a)).toBeHidden()
    await openFromNav(a, '문파')
    await expect(remote.locator('video')).toBeVisible()
// ... 기존 구현 생략
  } finally {
// ... 기존 구현 생략
    await b.close()
  }
})
```
