import { dateRange, daysBetween, monthBounds, shiftDate } from '../src/lib/dates.js'

const response = (data) => ({ json: { success: true, data, error: null } })

/**
 * 1. 지정한 한국 날짜를 기준으로 종료 수련 기록과 일별 적용 목표 구성
 * 2. 조회 기간·선택일·표시 월에 따라 순공 응답 범위 조정
 */
export async function mockStatisticsApi(page, state, today) {
  const records = [
    [today, '데이터베이스', 38, 6],
    [today, '알고리즘', 48, 6],
    [shiftDate(today, -1), '데이터베이스', 45, 18],
    [shiftDate(today, -1), '데이터베이스', 43, 12],
    [shiftDate(today, -9), '데이터베이스', 52, 12],
  ]
  const focusSeconds = (entries) => entries.reduce((seconds, row) => seconds + row[2] * 60, 0)
  function day(date) {
    const goal =
      date > today ? null : state.dailyGoals.findLast((goal) => goal.effectiveFrom <= date)
    const goalSeconds = goal ? goal.goalMinutes * 60 : null
    const seconds = focusSeconds(records.filter(([on]) => on === date))
    return {
      date,
      focusSeconds: seconds,
      goalSeconds,
      achievementPercent: goalSeconds ? Math.round((seconds * 100) / goalSeconds) : null,
      goalAchieved: goalSeconds ? seconds >= goalSeconds : null,
    }
  }
  await page.route('**/api/stats/focus/today', (route) => route.fulfill(response(day(today))))
  await page.route(/\/api\/stats\/focus\?/, (route) => {
    const query = new URL(route.request().url()).searchParams
    const from = query.get('from')
    const to = query.get('to')
    const detailDate = query.get('detailDate')
    const calendarMonth = query.get('calendarMonth')
    const month = calendarMonth ? monthBounds(calendarMonth) : { from, to }
    const chartStart = from > month.from ? from : month.from
    const chartEnd = to < month.to ? to : month.to
    const periodRecords = records.filter(([date]) => from <= date && date <= to)
    const details = detailDate
      ? periodRecords.filter(([date]) => date === detailDate)
      : periodRecords
    const subjects = [...new Set(details.map((row) => row[1]))]
      .map((name) => ({
        subjectId: name,
        name,
        colorKey: 'PINE',
        focusSeconds: focusSeconds(details.filter((row) => row[1] === name)),
      }))
      .sort((a, b) => b.focusSeconds - a.focusSeconds)
    return route.fulfill(
      response({
        from,
        to,
        totalFocusSeconds: focusSeconds(periodRecords),
        calendarMonth,
        days: dateRange(chartStart, 1 + daysBetween(chartStart, chartEnd)).map(day),
        breakdown: {
          date: detailDate,
          focusSeconds: focusSeconds(details),
          subjects,
          timeBuckets: [0, 6, 12, 18].map((fromHour) => ({
            fromHour,
            toHour: fromHour + 6,
            focusSeconds: focusSeconds(details.filter((row) => row[3] === fromHour)),
          })),
        },
      }),
    )
  })
}
