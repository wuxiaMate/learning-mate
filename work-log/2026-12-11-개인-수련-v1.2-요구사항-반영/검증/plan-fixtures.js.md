# plan-fixtures.js

다음 수련 계획과 연결 계획 조회에 필요한 브라우저 테스트 응답을 제공한다. [원본 파일](../../../frontend/e2e/plan-fixtures.js)

```javascript
// 추가 또는 수정
  await page.route('**/api/plans/*', (route) => {
    const url = new URL(route.request().url())
    const plan = state.plans.find(({ id }) => id === url.pathname.split('/').at(-1))
    if (!plan) return fail(route, 404, 'PLAN_NOT_FOUND')
    if (route.request().method() === 'GET') return reply(route, plan)
    if (route.request().method() === 'DELETE') {
      if (Number(url.searchParams.get('version')) !== plan.version)
        return fail(route, 409, 'CONCURRENT_MODIFICATION')
      if (plan.seriesId) deletedDays.add(plan.seriesId + plan.occurrenceDate)

// ... 기존 구현 생략

// 추가 또는 수정
      .map((plan) => (plan.seriesId === id ? { ...plan, seriesStopped: true } : plan))
    series.delete(id)
    return reply(route, { deletedPlanIds })
  })
  await page.route('**/api/plans/next?**', (route) => {
    const from = Date.parse(new URL(route.request().url()).searchParams.get('after'))
    const next = state.plans
      .filter((plan) => Date.parse(plan.startsAt) >= from)
      .sort((a, b) => Date.parse(a.startsAt) - Date.parse(b.startsAt))[0]
    return reply(route, next ?? null)
  })
  await page.route('**/api/plans/schedule?**', (route) => {
    const params = new URL(route.request().url()).searchParams
    const from = utcTime(params.get('from'), '00:00')
    const to = utcTime(shiftDay(params.get('to'), 1), '00:00')
```
