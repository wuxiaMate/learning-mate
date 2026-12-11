# support.js

[원본 파일](../../../frontend/e2e/support.js)

## 역할과 변경 내용

테스트 서버 대역이 활성 세션과 자동 종료 결과를 응답하고 기기별 충돌을 재현한다.

## 핵심 코드

```javascript
// 수정 또는 추가
import { expect } from '@playwright/test'

// ... 기존 구현 생략

export async function mockApi(
  page,
  { loggedIn = true, user = USER, callback = 'LOGGED_IN', time = NOW } = {},
) {

// ... 기존 구현 생략

  const sessions = new Map()
  await page.route(/\/api\/sessions\/active\?/, (route) => {
    const device = new URL(route.request().url()).searchParams.get('clientDeviceId')
    const active = state.activeSession
    if (!state.loggedIn) return route.fulfill(fail(401, 'UNAUTHENTICATED', '로그인이 필요해요.'))
    if (!active) return route.fulfill(ok(null))
    if (active.clientDeviceId !== device) {
      return route.fulfill(fail(409, 'SESSION_ON_OTHER_DEVICE', '다른 기기에서 수련 중이에요.'))
    }
    return route.fulfill(ok(active))
  })
  await page.route('**/api/sessions/*/recovery-result', (route) => {
    const sessionId = new URL(route.request().url()).pathname.split('/').at(-2)
    if (state.autoEndedSession?.id === sessionId) {
      return route.fulfill(ok(state.autoEndedSession))
    }
    return route.fulfill(fail(404, 'SESSION_NOT_FOUND', '수련을 찾을 수 없어요.'))
  })
  await page.route('**/api/sessions', (route) => {
    if (!state.loggedIn) return route.fulfill(fail(401, 'UNAUTHENTICATED', '로그인이 필요해요.'))
    const body = route.request().postDataJSON()
    state.calls.push({ type: 'start-session', body })
    const existing = sessions.get(body.clientKey)
    if (existing) return route.fulfill(ok(existing))
    if (state.activeSession) {
      return route.fulfill(fail(409, 'SESSION_ALREADY_ACTIVE', '이미 진행 중인 수련이 있어요.'))
    }
    const { clientDeviceId, kind, placeCode, startedAt, targetSeconds, title } = body
    const session = {
      id: body.clientKey,
      roundNo: sessions.size + 1,
      status: 'ACTIVE',
      clientDeviceId,
      lastSeenAt: startedAt,
      kind,
      placeCode,
      startedAt,
      targetSeconds,
      title,
    }
    sessions.set(body.clientKey, session)
    state.activeSession = session
    return route.fulfill({ status: 201, ...ok(session) })
  })
```
