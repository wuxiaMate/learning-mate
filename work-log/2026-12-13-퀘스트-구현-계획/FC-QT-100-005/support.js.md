# support.js · FC-QT-100-005

[원본](../../../frontend/e2e/support.js) · [작업 기록](../README.md)

수령 후 응답 상태를 모의한다. 수령 재검증과 원장·내공 단일 지급 구현에 사용한다.

## 핵심 구현 · 변경 위치는 아래 발췌 참고

```javascript
import { expect } from '@playwright/test'
import { mockPlanApi } from './plan-fixtures.js'
import { mockRecordApi } from './record-fixtures.js'
import { mockStatisticsApi } from './statistics-fixtures.js'
// … 기존 구현 생략
export async function mockApi(
  page,
  {
// … 기존 구현 생략
    serverTime: '2026-12-02T14:59:00Z',
    daily: questPage('DAILY', 4),
    weekly: questPage('WEEKLY', 15),
  }
// 수정 · 수령 후 응답 상태를 모의한다
  await page.route('**/api/quests/*/claim', (route) => {
    const fields = route.request().postDataJSON()
    state.calls.push({ type: 'claim', fields })
    const quest = state.quests[fields.periodType.toLowerCase()].quests[0]
    quest.status = 'CLAIMED'
    return route.fulfill(ok({ granted: true, reward: quest.reward }))
  })
  await page.route('**/api/quests', (route) => {
    state.calls.push({ type: 'quests' })
    return route.fulfill(ok(state.quests))
  })
  await page.route('**/api/auth/me', (route) =>
```
