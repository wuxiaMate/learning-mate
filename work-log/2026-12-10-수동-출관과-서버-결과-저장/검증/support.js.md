# support.js

브라우저 테스트에 종료 결과와 활성 세션 해제 응답을 제공해요. [원본 파일](../../../frontend/e2e/support.js)

```javascript
// 추가 또는 수정
  await page.route('**/api/sessions/*/end', (route) => {
    const sessionId = new URL(route.request().url()).pathname.split('/').at(-2)
    const { endedAt } = route.request().postDataJSON()
    state.calls.push({ type: 'end-session', sessionId, endedAt })
    const existing = endedSessions.get(sessionId)
    if (existing) return route.fulfill(ok(existing))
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
    endedSessions.set(sessionId, result)
    state.activeSession = null
    return route.fulfill(ok(result))
  })
  await page.route('**/api/sessions/*/recovery-result', (route) => {
    const sessionId = new URL(route.request().url()).pathname.split('/').at(-2)
    if (state.autoEndedSession?.id === sessionId) {
      return route.fulfill(ok(state.autoEndedSession))
    }
    return route.fulfill(fail(404, 'SESSION_NOT_FOUND', '수련을 찾을 수 없어요.'))
// … 기존 구현 생략
```
