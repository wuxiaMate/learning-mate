# support.js · FC-YD-100-006

[원본](../../../frontend/e2e/support.js) · [작업 기록](../README.md)

모의 원장 합계를 갱신한다. 한국 날짜별 지급 원장으로 연무장 오늘 내공 표시에 사용한다.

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
// 수정 · 모의 원장 합계를 갱신한다
  state.growth = { innerPower: 680, todayPower: 0, version: 0, realm: 'SAMRYU' }
  await page.route('**/api/growth', (route) => route.fulfill(ok(state.growth)))
  state.quests = {
    serverTime: '2026-12-02T14:59:00Z',
    daily: questPage('DAILY', 4),
    weekly: questPage('WEEKLY', 15),
// … 기존 구현 생략
    state.calls.push({ type: 'claim', fields })
    const quest = state.quests[fields.periodType.toLowerCase()].quests[0]
    quest.status = 'CLAIMED'
    state.growth.innerPower += quest.reward
    state.growth.todayPower += quest.reward
    state.growth.version++
    return route.fulfill(
      ok({ granted: true, reward: quest.reward, promotion: state.promotion, growth: state.growth }),
    )
  })
```
