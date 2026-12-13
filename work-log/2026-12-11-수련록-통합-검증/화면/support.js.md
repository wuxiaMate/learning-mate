# support.js

[support.js](../../../frontend/e2e/support.js)

support에서 수련록 통합 검증을 처리한다.

변경된 구현을 아래에 표시했다.

```javascript
import { expect } from '@playwright/test'
import { mockPlanApi } from './plan-fixtures.js'
import { mockRecordApi } from './record-fixtures.js'
import { mockStatisticsApi } from './statistics-fixtures.js'

// 시안 캡처를 찍은 날(2026-12-02 수요일)의 오후 1시로 시계를 맞춰요.
export const NOW = new Date('2026-12-02T13:00:00+09:00')
```

```javascript
      state.exams.splice(index, 1)
      return route.fulfill({ status: 204, body: '' })
    }
    state.exams[index] = { id, ...route.request().postDataJSON() }
    for (const plan of [...state.plans, ...state.records]) {
      if (plan.examId === id) plan.examName = state.exams[index].name
    }
    return route.fulfill(ok(state.exams[index]))
  })
```

```javascript
      ok(QUALIFICATION_NAMES.includes(keyword) ? examSchedules(keyword, year) : []),
    )
  })
  await mockPlanApi(page, state, effectiveFrom, addSubject)
  await mockRecordApi(page, state)
  const sessions = new Map()
  const sessionEvents = new Map()
  const endedSessions = new Map()
  const setups = new Map()
```

```javascript
      endReason: 'USER',
      focusSeconds: discarded ? 0 : focusSeconds,
    }
    endedSessions.set(sessionId, { clientDeviceId, result })
    if (!discarded) state.records.push({ ...session, ...result })
    state.activeSession = null
    return route.fulfill(ok(result))
  })
  await page.route('**/api/sessions/*/end-from-other-device', (route) => {
```

```javascript
    if (existing) return route.fulfill(ok(existing))
    if (state.activeSession) {
      return route.fulfill(fail(409, 'SESSION_ALREADY_ACTIVE', '이미 진행 중인 수련이 있어요.'))
    }
    const { clientDeviceId, kind, placeCode, planId, startedAt, targetSeconds, title, subjectId, examId } = body
    const session = {
      id: body.clientKey,
      roundNo: sessions.size + 1,
      status: 'ACTIVE',
```

```javascript
      lastSeenAt: startedAt,
      kind,
      placeCode,
      planId,
      subjectId,
      examId,
      startedAt,
      targetSeconds,
      title,
    }
```
