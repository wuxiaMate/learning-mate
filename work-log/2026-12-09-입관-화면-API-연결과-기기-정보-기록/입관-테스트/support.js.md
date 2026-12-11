# support.js

[원본 파일](../../../frontend/e2e/support.js)

## 역할과 변경 내용

기존 Playwright 수련 테스트에서 입관 API의 생성과 재시도 응답을 제공한다.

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
  await page.route('**/api/sessions', (route) => {
    if (!state.loggedIn) return route.fulfill(fail(401, 'UNAUTHENTICATED', '로그인이 필요해요.'))
    const body = route.request().postDataJSON()
    state.calls.push({ type: 'start-session', body })
    const existing = sessions.get(body.clientKey)
    if (existing) return route.fulfill(ok(existing))
    const { kind, placeCode, startedAt, targetSeconds, title } = body
    const session = {
      id: body.clientKey,
      roundNo: sessions.size + 1,
      status: 'ACTIVE',
      kind,
      placeCode,
      startedAt,
      targetSeconds,
      title,
    }
    sessions.set(body.clientKey, session)
    return route.fulfill({ status: 201, ...ok(session) })
  })
```
