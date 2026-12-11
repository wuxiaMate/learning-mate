# support.js

[원본 파일](../../../frontend/e2e/support.js)

기존 화면 테스트가 이벤트 API 호출을 가로채고 요청을 확인할 수 있도록 한다.

```javascript
// 수정
import { expect } from '@playwright/test'

// ... 기존 구현 생략

export async function mockApi(
  page,
  { loggedIn = true, user = USER, callback = 'LOGGED_IN', time = NOW, exams = [] } = {},
) {

// ... 기존 구현 생략

  await page.route('**/api/sessions/*/events', (route) => {
    const body = route.request().postDataJSON()
    state.calls.push({ type: 'session-events', body })
    if (state.activeSession) {
      state.activeSession.lastSeenAt =
        body.events.at(-1)?.occurredAt ?? state.activeSession.lastSeenAt
    }
    return route.fulfill(ok({ currentState: 'FOCUS' }))
  })
```
