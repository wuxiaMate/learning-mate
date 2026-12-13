# support.js · FC-TR-120-023

[원본](../../../frontend/e2e/support.js) · [작업 기록](../README.md)

승급 응답을 모의한다. 경지 도달 시 최초 수령에만 승급 연출 표시에 사용한다.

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
    const fields = route.request().postDataJSON()
    state.calls.push({ type: 'claim', fields })
    const quest = state.quests[fields.periodType.toLowerCase()].quests[0]
    quest.status = 'CLAIMED'
// 수정 · 승급 응답을 모의한다
    return route.fulfill(ok({ granted: true, reward: quest.reward, promotion: state.promotion }))
  })
  await page.route('**/api/quests', (route) => {
    state.calls.push({ type: 'quests' })
    return route.fulfill(ok(state.quests))
  })
```
