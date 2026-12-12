# record-fixtures.js

[record-fixtures.js](../../../frontend/e2e/record-fixtures.js)

record-fixtures에서 수련록 통합 검증을 처리한다.

변경된 구현을 아래에 표시했다.

```javascript
const dateFormat = new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Seoul' })

function dayOf(record) {
  return dateFormat.format(new Date(record.startedAt))
}

function seed(roundNo, title, startedAt, focusSeconds, kind = 'BREATHING') {
  return {
    id: 'fixture-record-' + roundNo,
    roundNo,
    title,
    kind,
    startedAt,
    endedAt: new Date(Date.parse(startedAt) + focusSeconds * 1000).toISOString(),
    targetSeconds: kind === 'SECLUSION' ? 3600 : null,
    focusSeconds,
    focusRate: 100,
    awaySeconds: 0,
    unknownSeconds: 0,
    pausedSeconds: 0,
    endReason: 'USER',
    reward: Math.floor(focusSeconds / 60),
  }
}

export async function mockRecordApi(page, state) {
  state.records = [
    seed(1, '데이터베이스 기출', '2026-11-23T14:10:00+09:00', 3120),
    seed(2, '알고리즘 요약', '2026-12-01T18:00:00+09:00', 5280),
    seed(3, 'DB 기출 풀이', '2026-12-02T09:30:00+09:00', 2280, 'SECLUSION'),
    seed(4, '자료구조 복습', '2026-12-02T11:00:00+09:00', 2880),
  ]
  const response = (route, data) => route.fulfill({ json: { success: true, data, error: null } })
  const normalize = (row) => {
    const subject = state.subjects.find(({ id }) => id === row.subjectId)
    const exam = state.exams.find(({ id }) => id === row.examId)
    return {
      ...row,
      subjectId: subject?.id ?? null,
      subjectName: subject?.name ?? null,
      examName: exam?.name ?? row.examName ?? null,
    }
  }
  function summarize(records, order = 'NEWEST') {
    const days = new Map()
    for (const record of records) {
      const date = dayOf(record)
      const day = days.get(date) ?? { date, sessionCount: 0, focusSeconds: 0 }
      day.sessionCount++
      day.focusSeconds += record.focusSeconds
      days.set(date, day)
    }
    return [...days.values()].sort((a, b) =>
      order === 'OLDEST' ? a.date.localeCompare(b.date) : b.date.localeCompare(a.date),
    )
  }

  await page.route(/\/api\/records(?:\/|\?|$)/, (route) => {
    const { pathname, searchParams } = new URL(route.request().url())
    const param = (name) => searchParams.get(name)
    const records = state.records.map(normalize)
    const month = param('month')
    const date = param('date')
    if (pathname.endsWith('/calendar')) {
      state.calls.push({ type: 'record-calendar', month })
      return response(route, summarize(records.filter((row) => dayOf(row).startsWith(month))))
    }
    if (
      pathname.endsWith('/records') ||
      pathname.endsWith('/search') ||
      pathname.endsWith('/search/dates')
    ) {
      const year = param('year')
      const prefix = month ? year + '-' + month.padStart(2, '0') : year
      const selected = pathname.endsWith('/records')
        ? records
        : records.filter(
            (row) =>
              dayOf(row).startsWith(prefix) &&
              (!param('subjectId') || row.subjectId === param('subjectId')) &&
              (param('withoutSubject') !== 'true' || !row.subjectId) &&
              (!param('examId') || row.examId === param('examId')) &&
              (!param('kind') || row.kind === param('kind')) &&
              (!param('title') || row.title.toLowerCase().includes(param('title').toLowerCase())),
          )
      if (pathname.endsWith('/dates')) {
        state.calls.push({ type: 'search-record-dates' })
        const days = summarize(selected, param('sort'))
        const page = Number(param('page') ?? 0)
        const size = month ? 31 : 10
        return response(route, {
          days: days.slice(page * size, (page + 1) * size),
          totalDays: days.length,
          page,
          size,
        })
      }
      state.calls.push({
        type: pathname.endsWith('/search') ? 'search-record-day' : 'record-day',
        date,
      })
      return response(
        route,
        selected
          .filter((row) => dayOf(row) === date)
          .sort((a, b) => Date.parse(a.startedAt) - Date.parse(b.startedAt)),
      )
    }
    const id = pathname.split('/').at(-1)
    const record = state.records.find((row) => row.id === id)
    if (!record) return route.fulfill({ status: 404 })
    if (route.request().method() === 'PATCH') {
      const fields = route.request().postDataJSON()
      state.calls.push({ type: 'edit-record', fields })
      Object.assign(record, fields)
      record.examName =
        state.exams.find((exam) => exam.id === fields.examId)?.name ?? record.examName
      return response(route, normalize(record))
    }
    const { startedAt, endedAt, focusSeconds } = record
    return response(route, {
      record: normalize(record),
      segments: [{ state: 'FOCUS', startedAt, endedAt, seconds: focusSeconds }],
      events: [
        { type: 'START', occurredAt: startedAt },
        { type: 'END', occurredAt: endedAt },
      ],
    })
  })
}
```
