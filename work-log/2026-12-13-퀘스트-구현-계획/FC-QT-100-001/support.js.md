# support.js · FC-QT-100-001

[원본](../../../frontend/e2e/support.js) · [작업 기록](../README.md)

브라우저 검증용 기간별 응답을 제공한다. 서버 기준 일일·주간 탭과 자정 갱신 연결에 사용한다.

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
// 수정 · 브라우저 검증용 기간별 응답을 제공한다
  state.quests = {
    serverTime: '2026-12-02T14:59:00Z',
    daily: questPage('DAILY', 4),
    weekly: questPage('WEEKLY', 15),
  }
  await page.route('**/api/quests', (route) => {
    state.calls.push({ type: 'quests' })
    return route.fulfill(ok(state.quests))
  })
  await page.route('**/api/auth/me', (route) =>
    route.fulfill(
      state.loggedIn ? ok(state.user) : fail(401, 'UNAUTHENTICATED', '로그인이 필요해요.'),
    ),
  )
// … 기존 구현 생략
    if (existing) return route.fulfill(ok(existing))
    if (state.activeSession) {
      return route.fulfill(fail(409, 'SESSION_ALREADY_ACTIVE', '이미 진행 중인 수련이 있어요.'))
    }
    const {
      clientDeviceId,
      kind,
      placeCode,
      planId,
      startedAt,
      targetSeconds,
      title,
      subjectId,
      examId,
    } = body
    const session = {
      id: body.clientKey,
      roundNo: sessions.size + 1,
      status: 'ACTIVE',
      clientDeviceId,
// … 기존 구현 생략
export async function startTraining(page, { kind = 'prepare', place, subject, minutes } = {}) {
  const dialog = panel(page)
  await page
// … 기존 구현 생략
  await dialog.getByRole('button', { name: '시작' }).click()
  await expect(dialog).toBeHidden()
  await expect(page.locator('main.yard')).toHaveClass(/focus-mode/)
}

function questPage(periodType, count) {
  const daily = periodType === 'DAILY'
  return {
    periodType,
    catalogVersion: 'v1',
    periodStart: daily ? '2026-12-02' : '2026-11-30',
    expiresAt: daily ? '2026-12-02T15:00:00Z' : '2026-12-06T15:00:00Z',
    candidateCount: daily ? 7 : 40,
    drawCount: count,
    daysLeft: daily ? 1 : 5,
    quests: Array.from({ length: count }, (_, i) => ({
      id: (daily ? 'd-' : 'w-') + i,
      title: i === 0 ? '순공 30분 쌓기' : '수련 ' + (i + 1) + '회 마치기',
      goal: i === 0 ? 30 : i + 1,
      unit: i === 0 ? '분' : '회',
      current: i === 0 ? 30 : 2,
      reward: 20,
      status: i === 0 ? 'CLAIMABLE' : i === 1 ? 'CLAIMED' : 'IN_PROGRESS',
    })),
  }
}
```
