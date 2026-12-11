# support.js

[원본 파일](../../../frontend/e2e/support.js)

시험 등록·수정 테스트용 API와 입관 및 복구 테스트용 API를 모두 같은 테스트 서버에서 응답하도록 한다.

```javascript
import { expect } from '@playwright/test'
// ... 기존 구현 생략
export async function mockApi(
  page,
  { loggedIn = true, user = USER, callback = 'LOGGED_IN', time = NOW, exams = [] } = {},
) {
  // ... 기존 구현 생략
  // 수정: 시험과 수련 테스트 상태를 한곳에 유지
  const state = {
    loggedIn,
    user,
    callback,
    calls: [],
    subjects: [],
    exams,
    activeSession: null,
    autoEndedSession: null,
    // ... 나머지 상태 생략
  }
  // ... 기존 과목 경로 생략
  let nextExamId = 1
  await page.route('**/api/exams', (route) => {
    if (!state.loggedIn) return route.fulfill(fail(401, 'UNAUTHENTICATED', '로그인이 필요해요.'))
    if (route.request().method() === 'GET') return route.fulfill(ok(state.exams))
    const exam = { id: `exam-${nextExamId++}`, ...route.request().postDataJSON() }
    state.exams.push(exam)
    return route.fulfill({ status: 201, ...ok(exam) })
  })
  await page.route('**/api/exams/*', (route) => {
    if (!state.loggedIn) return route.fulfill(fail(401, 'UNAUTHENTICATED', '로그인이 필요해요.'))
    const id = new URL(route.request().url()).pathname.split('/').at(-1)
    const index = state.exams.findIndex((exam) => exam.id === id)
    if (index === -1) return route.fulfill(fail(404, 'EXAM_NOT_FOUND', '시험을 찾을 수 없어요.'))
    if (route.request().method() === 'DELETE') {
      state.exams.splice(index, 1)
      return route.fulfill({ status: 204, body: '' })
    }
    state.exams[index] = { id, ...route.request().postDataJSON() }
    return route.fulfill(ok(state.exams[index]))
  })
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
  // ... 나머지 테스트 경로 생략
}
```
