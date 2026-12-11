# support.js

브라우저 API 대역에서 기기 식별자를 검증하고 저장한 출관 결과를 돌려준다. [원본 파일](../../../frontend/e2e/support.js)

```javascript
import { expect } from '@playwright/test'
import { mockPlanApi } from './plan-fixtures.js'

// ... 기존 구현 생략
// 수정
  await page.route('**/api/sessions/*/end', (route) => {
    const sessionId = new URL(route.request().url()).pathname.split('/').at(-2)
    const { clientDeviceId, endedAt } = route.request().postDataJSON()
    state.calls.push({ type: 'end-session', sessionId, clientDeviceId, endedAt })
    const existing = endedSessions.get(sessionId)
    const sessionDevice = (existing ?? state.activeSession)?.clientDeviceId
    if (sessionDevice && clientDeviceId !== sessionDevice) {
      return route.fulfill(fail(409, 'SESSION_ON_OTHER_DEVICE', '다른 기기에서 수련 중이에요.'))
    }
    if (existing) return route.fulfill(ok(existing.result))
    const session = state.activeSession
    if (session?.id !== sessionId) {
      return route.fulfill(fail(404, 'SESSION_NOT_FOUND', '수련을 찾을 수 없어요.'))
    }

    const discarded = Date.parse(endedAt) - Date.parse(session.startedAt) < 1000
    let focusSeconds = 0
    let cursor = Math.floor(Date.parse(session.startedAt) / 1000)
    let focused = true
    const events = sessionEvents.get(sessionId)?.values() ?? []
    for (const event of events) {
      if (event.type !== 'PAUSE' && event.type !== 'FOCUS') continue
      const time = Math.floor(Date.parse(event.occurredAt) / 1000)
      if (focused) focusSeconds += time - cursor
      focused = event.type === 'FOCUS'
      cursor = time
    }
    if (focused) focusSeconds += Math.floor(Date.parse(endedAt) / 1000) - cursor
    const result = {
      id: sessionId,
      status: discarded ? 'DISCARDED' : 'ENDED',
      startedAt: session.startedAt,
      endedAt,
      endReason: 'USER',
      focusSeconds: discarded ? 0 : focusSeconds,
    }
    endedSessions.set(sessionId, { clientDeviceId, result })
    state.activeSession = null
    return route.fulfill(ok(result))
  })
// ... 기존 구현 생략
```
