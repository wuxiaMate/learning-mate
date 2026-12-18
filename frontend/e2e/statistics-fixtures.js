import { dateRange, daysBetween, monthBounds, shiftDate, startOfWeek } from '../src/lib/dates.js'

const ranking = {
  TOTAL: [
    ['매화검존', 18420],
    ['암향부동', 16905],
    ['이십사수', 15230],
    ['청풍명월', 11870],
    ['자하신공', 10440],
    ['운해비검', 9315],
    ['낙화유수', 8120],
    ['묵향', 6760],
    ['홍매', 5980],
    ['송학', 5430],
    ['설화', 712],
    ['취죽', 695],
    ['청연', 680],
    ['백운', 664],
    ['소연', 651],
  ],
  WEEK: [
    ['홍매', 1260],
    ['매화검존', 1204],
    ['낙화유수', 1115],
    ['암향부동', 1049],
    ['자하신공', 960],
    ['이십사수', 931],
    ['청풍명월', 905],
    ['진해', 842],
    ['해묵', 790],
    ['송학', 744],
    ['설화', 402],
    ['소연', 391],
    ['청연', 386],
    ['취죽', 370],
    ['운검', 355],
  ],
}

const response = (data) => ({ json: { success: true, data, error: null } })

/**
 * 1. 지정한 한국 날짜를 기준으로 종료 수련 기록과 일별 적용 목표 구성
 * 2. 조회 기간·선택일·표시 월에 따라 순공 응답 범위 조정
 * 3. 요청한 누적·주간 랭킹 탭에 대응하는 테스트 스냅숏 제공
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
  await page.route('**/api/rankings/hwasan?*', (route) => {
    const period = new URL(route.request().url()).searchParams.get('period')
    const positions = period === 'TOTAL' ? 45 : 19
    const rows = ranking[period].map(([nickname, score], index) => {
      const position = index < 10 ? index + 1 : positions + index - 10
      const isMe = index === 12
      return {
        position,
        rank: position,
        nickname,
        score,
        isMe,
        realmCode: index < 3 ? 'CHOJEOLJEONG' : 'SAMRYU',
        realmTier: index < 3 ? 'HASU' : 'GOSU',
        weekFocusSeconds: 3600 * (index < 10 ? 20 - index : 6),
        changeType: isMe ? 'UP' : 'SAME',
        rankDelta: isMe ? 2 : 0,
        topPercent: isMe ? Math.ceil((position * 100) / 128) : null,
      }
    })
    return route.fulfill(
      response({
        period,
        periodStart: period === 'WEEK' ? startOfWeek(today) : null,
        capturedAt: '2026-12-02T04:00:00Z',
        memberCount: 128,
        top: rows.slice(0, 10),
        nearMe: rows.slice(10),
        me: rows.find((row) => row.isMe),
      }),
    )
  })
}
