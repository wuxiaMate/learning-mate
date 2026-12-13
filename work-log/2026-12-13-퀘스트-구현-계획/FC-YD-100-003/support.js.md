# support.js · FC-YD-100-003

[원본](../../../frontend/e2e/support.js) · [작업 기록](../README.md)

성장 조회와 지급 결과를 함께 바꾼다. 캐릭터에 회원별 잔액과 다음 경지 표시에 사용한다.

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
// 수정 · 성장 조회와 지급 결과를 함께 바꾼다
  state.growth = { innerPower: 680, version: 0, realm: 'SAMRYU' }
  await page.route('**/api/growth', (route) => route.fulfill(ok(state.growth)))
  state.quests = {
    serverTime: '2026-12-02T14:59:00Z',
    daily: questPage('DAILY', 4),
    weekly: questPage('WEEKLY', 15),
  }
// … 기존 구현 생략
    const fields = route.request().postDataJSON()
    state.calls.push({ type: 'claim', fields })
    const quest = state.quests[fields.periodType.toLowerCase()].quests[0]
    quest.status = 'CLAIMED'
    state.growth.innerPower += quest.reward
    state.growth.version++
    return route.fulfill(
      ok({ granted: true, reward: quest.reward, promotion: state.promotion, growth: state.growth }),
    )
  })
  await page.route('**/api/quests', (route) => {
    state.calls.push({ type: 'quests' })
    return route.fulfill(ok(state.quests))
  })
```
