import { randomUUID } from 'node:crypto'
import { expect, test } from '@playwright/test'
import { openFromNav, panel } from './support.js'

// 로컬 테스트 DB와 실제 Spring 서버를 연결한 경우에만 실행한다.
test.skip(process.env.ROOM_LIVE_TEST !== '1', '별도 테스트 DB와 로컬 로그인 필요')
const liveKitEnabled = process.env.ROOM_MEDIA_LIVEKIT_TEST === '1'

async function post(page, path, data) {
  const response = await page.request.post('/api' + path, { data })
  expect(response.ok(), await response.text()).toBeTruthy()
  return (await response.json()).data
}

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
  let hostGrant
  if (liveKitEnabled) {
    a.on('websocket', (socket) => {
      if (!new URL(socket.url()).pathname.endsWith('/api/room-socket')) return
      socket.on('framereceived', ({ payload }) => {
        const message = JSON.parse(payload.toString())
        if (message.type === 'hello' && message.media && !hostGrant) {
          const claims = Buffer.from(message.media.token.split('.')[1], 'base64url')
          hostGrant = JSON.parse(claims.toString()).video
        }
      })
    })
    // 화면 밝기가 바뀌는 가상 카메라로 실제 송출과 상체 미감지를 함께 검사한다.
    await b.addInitScript(() => {
      window.cameraOpens = 0
      navigator.mediaDevices.getUserMedia = async () => {
        window.cameraOpens++
        const source = document.createElement('canvas')
        source.width = 640
        source.height = 360
        const context = source.getContext('2d')
        let frame = 0
        const draw = () => {
          context.fillStyle = frame++ % 2 ? '#282828' : '#181818'
          context.fillRect(0, 0, source.width, source.height)
        }
        draw()
        const stream = source.captureStream(15)
        window.cameraTrack = stream.getVideoTracks()[0]
        const timer = setInterval(() => {
          if (stream.active) draw()
          else clearInterval(timer)
        }, 70)
        return stream
      }
    })
  }
  let focus
  await post(a, '/dev/login', { nickname: '테스트 계정 A' })
  const room = await post(a, '/rooms', {
    requestKey: randomUUID(),
    name: title,
    category: 'CODING',
    goalMinutes: 60,
    firstNotice: '기존 고정 글',
    capacity: 3,
  })
  const path = '/api/rooms/' + room.id
  let guest = false
  try {
    await a.goto('/')
    await openFromNav(a, '문파')
    await panel(a)
      .getByLabel('방 검색')
      .fill('없는방' + title)
    await expect(panel(a)).toContainText('검색 결과가 없어요')
    await panel(a).getByLabel('방 검색').fill(title)
    await button(a, title + ' 입장').click()
    const myAvatar = panel(a).locator('[data-seat="me"]')
    await expect(myAvatar.locator('img.seat-pet')).toBeVisible()
    await button(a, '멤버 초대').click()
    await button(a, '24시간 초대 코드 발급').click()
    const link = panel(a).getByLabel('초대 링크')
    await expect(link).toBeVisible()
    await b.goto(await link.inputValue())
    await b.getByRole('button', { name: '테스트 계정 B로 입장' }).click()
    await panel(b).locator('input[name="nickname"]').fill('영상검증')
    await panel(b).locator('input[value="camera"]').check()
    await panel(b).locator('[name="cameraAgreed"]').check()
    await button(b, '입장하기').click()
    await expect(panel(b).locator('[data-seat="me"]')).toBeVisible()
    guest = true
    await expect(panel(b).locator('[data-seat="member"] img.seat-pet')).toBeVisible()
    await expect
      .poll(() => remote.locator('video').evaluateAll((list) => list[0]?.videoWidth ?? 0))
      .toBeGreaterThan(0)
    if (liveKitEnabled) {
      expect(hostGrant).toMatchObject({
        canSubscribe: true,
        canPublish: false,
        canPublishSources: [],
      })
      expect(await b.evaluate(() => window.cameraOpens)).toBe(1)
      await expect(panel(b).getByText('카메라에서 상체가 보이지 않아요.')).toBeVisible({
        timeout: 20000,
      })
      await expect(panel(a).getByText('카메라에서 상체가 보이지 않아요.')).toHaveCount(0)
    }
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
    await panel(a).locator('.room-notice-bar').click()
    await panel(a).locator('textarea[name="notice"]').fill('오늘 새 공지')
    await button(a, '공지 올리기').click()
    await expect(panel(a).locator('.room-notice').first()).toContainText('오늘 새 공지')
    await expect(panel(b).locator('.room-notice-bar')).toContainText('오늘 새 공지')
    await button(a, '‹ 수련방으로').click()
    await button(b, '창 닫기').click()
    focus = await post(b, '/sessions', {
      clientKey: randomUUID(),
      clientDeviceId,
      kind: 'BREATHING',
      title: '순공 검증',
      placeCode: 'YARD',
      startedAt: new Date().toISOString(),
    })
    await expect(remote).toHaveClass(/state-studying/, { timeout: 5000 })
    await expect(panel(a).locator('.room-seat').first()).toContainText('영상검증')
    const timer = remote.locator('.room-seat-time')
    const before = await timer.textContent()
    await expect(timer).not.toHaveText(before, { timeout: 3500 })
    const state = (type) =>
      post(b, '/sessions/' + focus.id + '/events', {
        clientDeviceId,
        events: [
          { eventId: randomUUID(), type, source: 'USER', occurredAt: new Date().toISOString() },
        ],
      })
    await state('PAUSE')
    await expect(remote.locator('.seat-clock')).toBeVisible({ timeout: 5000 })
    const paused = await timer.textContent()
    await expect(timer).toHaveText(paused)
    await a.waitForTimeout(1300)
    expect(await timer.textContent()).toBe(paused)
    await state('FOCUS')
    await expect(remote).toHaveClass(/state-studying/, { timeout: 5000 })
    await openFromNav(b, '문파')
    await button(a, '내 자리 설정').click()
    await panel(a).locator('input[value="camera"]').check()
    await panel(a).locator('[name="cameraAgreed"]').check()
    await button(a, '내 자리 저장').click()
    await expect
      .poll(() => myAvatar.locator('video').evaluateAll((items) => items[0]?.videoWidth ?? 0))
      .toBeGreaterThan(0)
    const otherVideo = panel(b).locator('[data-seat="member"] video')
    await expect
      .poll(() => otherVideo.evaluateAll((list) => list[0]?.videoWidth ?? 0))
      .toBeGreaterThan(0)
    await expect(remote.locator('video')).toBeVisible()
    await button(b, '영상 끄기').click()
    if (liveKitEnabled)
      await expect.poll(() => b.evaluate(() => window.cameraTrack.readyState)).toBe('ended')
    await expect(otherVideo).toBeVisible()
    await expect(remote.locator('video')).toHaveCount(0)
    await expect(remote.locator('img.seat-pet')).toBeVisible()
    await button(b, '‹ 문파로 나가기').click()
    await expect(panel(b)).toHaveAttribute('data-panel', 'together')
    await a.reload()
    await openFromNav(a, '문파')
    await expect(remote).toContainText('영상검증')
    await expect(myAvatar.locator('img.seat-pet')).toBeVisible()
  } finally {
    if (focus)
      await post(b, '/sessions/' + focus.id + '/end', {
        clientDeviceId,
        endedAt: new Date().toISOString(),
      })
    if (guest) expect((await b.request.delete(path + '/members/me')).ok()).toBeTruthy()
    expect((await a.request.delete(path + '/members/me')).ok()).toBeTruthy()
    await b.close()
  }
})
