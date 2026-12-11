# support.js

시험·계획 API와 수련 API를 같은 브라우저 테스트에서 사용할 수 있게 한다. [원본 파일](../../../frontend/e2e/support.js)

```javascript
// 수정
import { expect } from '@playwright/test'
import { mockPlanApi } from './plan-fixtures.js'

// 시안 캡처를 찍은 날(2026-12-02 수요일)의 오후 1시로 시계를 맞춰요.
export const NOW = new Date('2026-12-02T13:00:00+09:00')
// … 기존 구현 생략

// 수정
  await mockPlanApi(page, state, effectiveFrom, addSubject)
  const sessions = new Map()
  const sessionEvents = new Map()
  const endedSessions = new Map()
  await page.route(/\/api\/sessions\/active\?/, (route) => {
    const device = new URL(route.request().url()).searchParams.get('clientDeviceId')
    const active = state.activeSession
    if (!state.loggedIn) return route.fulfill(fail(401, 'UNAUTHENTICATED', '로그인이 필요해요.'))
    if (!active) return route.fulfill(ok(null))
// … 기존 구현 생략

// 수정
    const { clientDeviceId, kind, placeCode, planId, startedAt, targetSeconds, title } = body
    const session = {
      id: body.clientKey,
      roundNo: sessions.size + 1,
      status: 'ACTIVE',
      clientDeviceId,
      lastSeenAt: startedAt,
      kind,
      placeCode,
// … 기존 구현 생략
```
