const shiftDay = (date, days) => {
  const value = new Date(date + 'T00:00:00Z')
  value.setUTCDate(value.getUTCDate() + days)
  return value.toISOString().slice(0, 10)
}

const utcTime = (day, time) => new Date(day + 'T' + time + ':00+09:00').toISOString()
const overlaps = (left, right) => left.startsAt < right.endsAt && left.endsAt > right.startsAt

function times(date, start, end) {
  return {
    startsAt: utcTime(date, start),
    endsAt: utcTime(end === '00:00' || end < start ? shiftDay(date, 1) : date, end),
  }
}

function initialPlans(today) {
  return [
    ['morning-db', 'DB 기출 풀이', '데이터베이스', 0, '09:30', '10:10', 40, 'sql', 2280],
    ['morning-algo', '자료구조 복습', '알고리즘', 0, '11:00', '11:50', 50, null, 2880],
    ['db', '정규화 개념 정리', '데이터베이스', 0, '14:00', '14:50', 50, 'sql'],
    ['dp', '백준 DP 3문제', '알고리즘', 0, '16:20', '17:00', 40],
    ['rc', '토익 RC 오답', '영어', 0, '20:00', '20:30', 30, 'toeic'],
    ['sql', 'DB 기출 풀이', '데이터베이스', 1, '14:00', '14:40', 40, 'sql'],
    ['practice', '정보처리기사 모의고사', '데이터베이스', 2, '16:00', '17:00', 60, 'sql'],
    ['read', '알고리즘 복습', '알고리즘', 3, '15:00', '15:45', 45],
  ].map(
    ([
      id,
      title,
      subjectName,
      offset,
      start,
      end,
      targetMinutes,
      examId,
      actualFocusSeconds = 0,
    ]) => ({
      id,
      title,
      subjectName,
      examId,
      examName: { sql: '정보처리기사', toeic: '토익' }[examId],
      colorKey: 'GREEN',
      targetMinutes,
      version: 0,
      actualFocusSeconds,
      ...times(shiftDay(today, offset), start, end),
    }),
  )
}

export async function mockPlanApi(page, state, today, addSubject) {
  state.plans = initialPlans(today)
  state.planCalls = []
  const series = new Map()
  const deletedDays = new Set()
  let nextPlan = 0
  let nextSeries = 0

  function reply(route, data, status = 200) {
    return route.fulfill({ status, json: { success: true, data, error: null } })
  }

  function fail(route, status, code, details) {
    return route.fulfill({ status, json: { success: false, data: null, error: { code, details } } })
  }

  function matchingDetails(details, previous) {
    const subjectNames = state.subjects
    const subject = details.subjectId
      ? subjectNames.find(({ id }) => id === details.subjectId)
      : details.subjectName &&
        (subjectNames.find(({ name }) => name === details.subjectName) ??
          addSubject(details.subjectName, 'PINE'))
    const exam = state.exams.find(({ id }) => id === details.examId)
    return {
      title: details.title,
      subjectId: subject?.id,
      subjectName: subject?.name,
      examId: details.examId,
      examName: exam?.name ?? (details.examId === previous?.examId ? previous?.examName : null),
      colorKey: details.colorKey,
      targetMinutes: details.targetMinutes,
    }
  }

  function saveOne(route, previous) {
    const body = route.request().postDataJSON()
    const interval = times(body.date, body.details.startTime, body.details.endTime)
    if (previous && body.version !== previous.version)
      return fail(route, 409, 'CONCURRENT_MODIFICATION')
    const conflict = state.plans.find(
      (plan) => plan.id !== previous?.id && overlaps(plan, interval),
    )
    if (conflict) return fail(route, 409, 'PLAN_OVERLAP', conflict)
    const plan = {
      ...previous,
      ...matchingDetails(body.details, previous),
      ...interval,
      id: previous?.id ?? `plan-${++nextPlan}`,
      detached: Boolean(previous?.seriesId),
      version: previous ? previous.version + 1 : 0,
    }
    state.plans = [...state.plans.filter(({ id }) => id !== plan.id), plan]
    state.planCalls.push({ method: route.request().method(), body })
    return reply(route, plan, previous ? 200 : 201)
  }

  function saveSeries(route, previous) {
    const body = route.request().postDataJSON()
    const saved = {
      ...matchingDetails(body.details, previous),
      id: previous?.id ?? `series-${++nextSeries}`,
      startsOn: previous?.startsOn ?? body.startsOn,
      endsOn: body.endsOn,
      weekdays: body.weekdays,
      repeatType: body.repeatType,
      startTime: body.details.startTime,
      endTime: body.details.endTime,
      version: previous ? previous.version + 1 : 0,
    }
    const from = previous ? shiftDay(today, 1) : saved.startsOn
    state.plans = state.plans.filter(
      (plan) => plan.seriesId !== saved.id || plan.detached || plan.occurrenceDate < from,
    )
    const skippedDates = []
    for (let date = from; date <= saved.endsOn; date = shiftDay(date, 1)) {
      const weekday = new Date(date + 'T00:00:00Z').getUTCDay() || 7
      if (saved.repeatType === 'WEEKLY' && !saved.weekdays.includes(weekday)) continue
      if (deletedDays.has(saved.id + date)) continue
      if (state.plans.some((plan) => plan.seriesId === saved.id && plan.occurrenceDate === date))
        continue
      const interval = times(date, saved.startTime, saved.endTime)
      if (state.plans.some((plan) => overlaps(plan, interval))) skippedDates.push(date)
      else
        state.plans.push({
          ...saved,
          ...interval,
          id: `plan-${++nextPlan}`,
          seriesId: saved.id,
          occurrenceDate: date,
        })
    }
    series.set(saved.id, saved)
    state.planCalls.push({ method: route.request().method(), body })
    return reply(route, { series: saved, skippedDates }, previous ? 200 : 201)
  }

  await page.route('**/api/plans', (route) => saveOne(route))
  await page.route('**/api/plans/*', (route) => {
    const url = new URL(route.request().url())
    const plan = state.plans.find(({ id }) => id === url.pathname.split('/').at(-1))
    if (!plan) return fail(route, 404, 'PLAN_NOT_FOUND')
    if (route.request().method() === 'GET') return reply(route, plan)
    if (route.request().method() === 'DELETE') {
      if (Number(url.searchParams.get('version')) !== plan.version)
        return fail(route, 409, 'CONCURRENT_MODIFICATION')
      if (plan.seriesId) deletedDays.add(plan.seriesId + plan.occurrenceDate)
      state.plans = state.plans.filter(({ id }) => id !== plan.id)
      state.planCalls.push({ method: 'DELETE', id: plan.id, version: plan.version })
      return route.fulfill({ status: 204, body: '' })
    }
    return saveOne(route, plan)
  })
  await page.route('**/api/plans/series', (route) => saveSeries(route))
  await page.route('**/api/plans/series/*', (route) => {
    const id = new URL(route.request().url()).pathname.split('/').at(-1)
    const saved = series.get(id)
    if (!saved) return fail(route, 404, 'PLAN_SERIES_NOT_FOUND')
    if (route.request().method() === 'GET') return reply(route, saved)
    return saveSeries(route, saved)
  })
  await page.route('**/api/plans/series/*/after/*', (route) => {
    const url = new URL(route.request().url())
    const parts = url.pathname.split('/')
    const id = parts.at(-3)
    const saved = series.get(id)
    if (!saved) return fail(route, 404, 'PLAN_SERIES_NOT_FOUND')
    if (Number(url.searchParams.get('version')) !== saved.version)
      return fail(route, 409, 'CONCURRENT_MODIFICATION')
    const anchor = state.plans.find((plan) => plan.id === parts.at(-1) && plan.seriesId === id)
    if (!anchor) return fail(route, 404, 'PLAN_NOT_FOUND')
    const anchorDate = new Date(Date.parse(anchor.startsAt) + 9 * 60 * 60 * 1000)
      .toISOString()
      .slice(0, 10)
    const from = shiftDay(anchorDate > today ? anchorDate : today, 1)
    const removed = state.plans.filter(
      (plan) =>
        plan.seriesId === id &&
        plan.occurrenceDate >= from &&
        plan.startsAt >= utcTime(from, '00:00') &&
        !plan.detached &&
        !plan.actualFocusSeconds,
    )
    const deletedPlanIds = removed.map((plan) => plan.id)
    state.plans = state.plans
      .filter((plan) => !deletedPlanIds.includes(plan.id))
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
    return reply(route, {
      plans: state.plans
        .filter((plan) => overlaps(plan, { startsAt: from, endsAt: to }))
        .map((plan) => ({
          plan,
          actualFocusSeconds: plan.actualFocusSeconds ?? 0,
          active: false,
          pushed: false,
          canDelete: true,
        })),
      unplannedSessions: [],
    })
  })
}
