# support.js

서버 수련 환경과 다른 기기 출관 응답을 브라우저 테스트에 연결한다. [원본 파일](../../../frontend/e2e/support.js)

```javascript
// 추가 또는 수정
function ok(data) {
  return { json: { success: true, data, error: null } }
}

function fail(status, code, message, details) {
  return { status, json: { success: false, data: null, error: { code, message, details } } }
}

/**
 * 백엔드 인증 API(docs/backend/01-auth.md)를 흉내 내요.

// ... 기존 구현 생략

// 추가 또는 수정
  await mockPlanApi(page, state, effectiveFrom, addSubject)
  const sessions = new Map()
  const sessionEvents = new Map()
  const endedSessions = new Map()
  const setups = new Map()
  let setupVersion = 0
  await page.route('**/api/users/me/training-setup/*', (route) => {
    const kind = new URL(route.request().url()).pathname.split('/').at(-1)
    if (route.request().method() === 'PUT') {
      const { version, ...setup } = route.request().postDataJSON()
      if (version !== setupVersion) return route.fulfill(fail(409, 'CONCURRENT_MODIFICATION'))
      setups.set(kind, setup)
      setupVersion++
    }
    const setup = setups.get(kind) ?? null
    const subjectName = state.subjects.find(({ id }) => id === setup?.subjectId)?.name ?? null
    return route.fulfill(ok({ version: setupVersion, setup, subjectName }))
  })
  await page.route(/\/api\/sessions\/active\?/, (route) => {
    const device = new URL(route.request().url()).searchParams.get('clientDeviceId')
    const active = state.activeSession
    if (!state.loggedIn) return route.fulfill(fail(401, 'UNAUTHENTICATED', '로그인이 필요해요.'))
    if (!active) return route.fulfill(ok(null))
    if (active.clientDeviceId !== device) {
      return route.fulfill(
        fail(409, 'SESSION_ON_OTHER_DEVICE', '다른 기기에서 수련 중이에요.', {
          sessionId: active.id,
        }),
      )
    }
    return route.fulfill(ok(active))
  })
  await page.route('**/api/sessions/*/events', (route) => {

// ... 기존 구현 생략

// 추가 또는 수정
    endedSessions.set(sessionId, { clientDeviceId, result })
    state.activeSession = null
    return route.fulfill(ok(result))
  })
  await page.route('**/api/sessions/*/end-from-other-device', (route) => {
    const id = new URL(route.request().url()).pathname.split('/').at(-2)
    state.calls.push({ type: 'end-from-other-device', id })
    if (state.activeSession?.id !== id) {
      return route.fulfill(fail(404, 'SESSION_NOT_FOUND', '수련을 찾을 수 없어요.'))
    }
    state.activeSession = null
    return route.fulfill(ok({ id, status: 'ENDED', endReason: 'USER', focusSeconds: 180 }))
  })
  await page.route('**/api/sessions/*/recovery-result', (route) => {
    const sessionId = new URL(route.request().url()).pathname.split('/').at(-2)
    if (state.autoEndedSession?.id === sessionId) {
      return route.fulfill(ok(state.autoEndedSession))

// ... 기존 구현 생략

// 추가 또는 수정
 * paused면 시계를 멈춰 두고 clock.fastForward로만 시간을 보내요. (수련 시간을 정확히 재려고)
 */
export async function enterYard(page, { time = NOW, paused = false, ...options } = {}) {
  if (paused) {
    // 가상 시계를 수십 분 이동하는 테스트에는 종료되지 않는 브라우저 영상 트랙을 사용한다.
    await page.addInitScript(() => {
      const camera = { kind: 'videoinput', deviceId: 'test-camera', label: '테스트 카메라' }
      const canvases = new Set()
      navigator.mediaDevices.getUserMedia = async () => {
        const canvas = document.createElement('canvas')
        canvas.width = 32
        canvas.height = 32
        canvas.getContext('2d').fillRect(0, 0, 32, 32)
        const stream = canvas.captureStream(1)
        canvases.add(canvas)
        const track = stream.getVideoTracks()[0]
        const stop = track.stop.bind(track)
        track.stop = () => {
          canvases.delete(canvas)
          stop()
        }
        track.getSettings = () => ({ deviceId: camera.deviceId })
        return stream
      }
      navigator.mediaDevices.enumerateDevices = async () => [camera]
    })
    await page.clock.install({ time: new Date(time.getTime() - 60_000) })
    await page.clock.pauseAt(time)
  } else {
    await page.clock.install({ time })
```
