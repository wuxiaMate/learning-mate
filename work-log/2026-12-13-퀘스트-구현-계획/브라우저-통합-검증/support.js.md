# support.js · 브라우저-통합-검증

[원본](../../../frontend/e2e/support.js) · [작업 기록](../README.md)

모의 방 목록을 제공해 로컬 서버 상태에 영향받지 않도록 한다. 실서버 두 기기 수령 검증과 모의 테스트 격리에 사용한다.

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
      summary: marketingTerms.summary,
    },
    dailyGoals: [{ effectiveFrom: '2026-11-01', goalMinutes: 120 }],
  }
// 수정 · 모의 방 목록을 제공해 로컬 서버 상태에 영향받지 않도록 한다
  await page.route(/\/api\/rooms(?:\?|$)/, (route) =>
    route.fulfill(ok({ rooms: [], totalCount: 0 })),
  )
  state.growth = { innerPower: 680, todayPower: 0, version: 0, realm: 'SAMRYU' }
  await page.route('**/api/growth', (route) => route.fulfill(ok(state.growth)))
  state.quests = {
    serverTime: '2026-12-02T14:59:00Z',
    daily: questPage('DAILY', 4),
```
