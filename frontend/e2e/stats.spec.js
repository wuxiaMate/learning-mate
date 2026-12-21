import { expect, test } from '@playwright/test'
import { enterYard, openFromNav, panel, panelTitle, showStatusBoard } from './support.js'

/** 1. 서버의 오늘 순공과 목표 초를 기준으로 연무장 시간·달성 상태·달성률 표시 확인 */
test('연무장 오늘 수련 현황은 서버의 순공과 목표 달성률을 표시해요', async ({ page }) => {
  await enterYard(page)
  await page.route('**/api/stats/focus/today', (route) =>
    route.fulfill({
      json: {
        success: true,
        data: {
          date: '2026-12-02',
          focusSeconds: 9000,
          goalSeconds: 7200,
          achievementPercent: 125,
          goalAchieved: true,
        },
        error: null,
      },
    }),
  )
  await page.reload()
  await showStatusBoard(page)
  await expect(page.locator('#status-today-duration')).toHaveText('2시간 30분')
  await expect(page.locator('#status-goal-notice')).toHaveText('오늘 목표 달성')
  await expect(page.locator('.status-goal-percent')).toHaveText('125%')
})

/**
 * 1. 서버의 기간 합계와 과목별 순공 표시 확인
 * 2. 날짜 선택 후 해당 날짜의 상세 행만 갱신되고 기간 합계는 유지되는지 검증
 */
test('통계는 서버의 확정 순공을 표시하고 날짜 선택을 서버에 전달해요', async ({ page }) => {
  await enterYard(page)
  await page.route(/\/api\/stats\/focus\?/, (route) => {
    const params = new URL(route.request().url()).searchParams
    const date = params.get('detailDate')
    return route.fulfill({
      json: {
        success: true,
        data: {
          from: params.get('from'),
          to: params.get('to'),
          totalFocusSeconds: 3600,
          days: [
            { date: '2026-12-02', focusSeconds: 3600, goalSeconds: 7200, achievementPercent: 50 },
          ],
          breakdown: {
            date,
            focusSeconds: 3600,
            subjects: [
              {
                subjectId: 'subject-1',
                name: date ? '선택한 날' : '서버 과목',
                colorKey: 'PINE',
                focusSeconds: 3600,
              },
            ],
            timeBuckets: [{ fromHour: 6, toHour: 12, focusSeconds: 3600 }],
          },
        },
        error: null,
      },
    })
  })
  await openFromNav(page, '순공 통계')
  const dialog = panel(page)
  await expect(dialog.locator('.stats-total strong')).toHaveText('1시간')
  await expect(dialog.getByText('서버 과목')).toBeVisible()
  await dialog.locator('[data-stats-day="2026-12-02"]').click()
  await expect(dialog.getByText('선택한 날')).toBeVisible()
  await expect(dialog.locator('.stats-total strong')).toHaveText('1시간')
})

test('주간 통계: 요일별 막대와 하루 목표선, 날짜를 눌러 과목별·시간대별로 좁혀요', async ({
  page,
}) => {
  await enterYard(page)
  await openFromNav(page, '순공 통계')
  const dialog = panel(page)
  await expect(panelTitle(page)).toHaveText('순공 통계')
  await expect(dialog.locator('.stats-span')).toHaveText('11월 30일 ~ 12월 6일')
  await expect(dialog.locator('.stats-total strong')).toHaveText('2시간 54분')
  await expect(dialog.locator('.stats-total')).toHaveText('2시간 54분')
  await expect(dialog.locator('[data-stats-period="week"]')).toHaveAttribute('aria-pressed', 'true')
  await expect(dialog.locator('#stats-chart-title')).toHaveText('요일별 순공')
  await expect(dialog.locator('.stats-goal-note')).toHaveText('하루 목표 2시간')
  // 막대 위 값은 좁은 칸에서도 한 줄이 되도록 '시:분'으로 줄여 보여요.
  await expect(dialog.locator('.stats-day-value')).toHaveText([
    '',
    '1:28',
    '1:26',
    '',
    '',
    '',
    '',
  ])
  await expect(dialog.locator('[data-stats-day="2026-12-04"] .stats-day-plot > span')).toHaveCount(
    0,
  )
  await expect(dialog.locator('[data-stats-day="2026-12-02"] .stats-day-goal')).toBeVisible()
  await expect(dialog.locator('.stats-day-column[aria-current="date"]')).toHaveAttribute(
    'aria-label',
    '12월 2일 (수), 순공 1시간 26분, 하루 목표의 72%',
  )
  await expect(dialog.locator('[data-stats-step="1"]')).toBeDisabled()
  await expect(dialog.locator('.stats-by-subject dt')).toHaveText(['데이터베이스', '알고리즘'])
  await expect(dialog.locator('.stats-by-subject strong')).toHaveText(['2시간 6분', '48분'])
  await expect(dialog.locator('.stats-by-time dt')).toHaveText([
    '심야 00–06시',
    '오전 06–12시',
    '오후 12–18시',
    '저녁 18–24시',
  ])

  await dialog.locator('[data-stats-day="2026-12-01"]').click()
  await expect(dialog.locator('#stats-detail-title')).toHaveText('12월 1일 (화)')
  await expect(dialog.locator('[data-stats-day="2026-12-01"]')).toHaveAttribute(
    'aria-pressed',
    'true',
  )
  await expect(dialog.locator('.stats-by-subject strong')).toHaveText(['1시간 28분'])
  await expect(dialog.locator('.stats-by-time strong')).toHaveText(['0분', '0분', '43분', '45분'])
  await dialog.getByRole('button', { name: '기간 전체' }).click()
  await expect(dialog.locator('#stats-detail-title')).toHaveText('기간 전체')
  await expect(dialog.locator('[data-stats-day="2026-12-01"]')).toBeFocused()

  await dialog.locator('[data-stats-day="2026-12-04"]').click()
  await expect(dialog.locator('.stats-by-subject .journal-empty')).toHaveText(
    '이날 수련 기록이 없어요.',
  )

  await dialog.getByRole('button', { name: '이전 기간' }).click()
  await expect(dialog.locator('.stats-span')).toHaveText('11월 23일 ~ 11월 29일')
  await expect(dialog.locator('.stats-total strong')).toHaveText('52분')
  await expect(dialog.locator('#stats-detail-title')).toHaveText('기간 전체')
  await dialog.getByRole('button', { name: '이번 주' }).click()
  await expect(dialog.locator('.stats-span')).toHaveText('11월 30일 ~ 12월 6일')
})

/**
 * 1. 상세 날짜와 이전 기간 요청의 응답을 잠시 보류
 * 2. 대기 중 마지막으로 표시한 기간 라벨·차트·상세 목록 유지 확인
 * 3. 각 응답이 도착하면 표시 영역을 새 데이터로 갱신하는지 확인
 */
test('순공 통계는 새 응답을 기다리는 동안 기존 차트와 상세를 유지해요', async ({ page }) => {
  await enterYard(page)
  const detailResponse = Promise.withResolvers()
  const periodResponse = Promise.withResolvers()
  await page.route(/\/api\/stats\/focus\?/, async (route) => {
    const params = new URL(route.request().url()).searchParams
    if (params.get('detailDate') === '2026-12-01') {
      await detailResponse.promise
    } else if (params.get('from') === '2026-11-23') {
      await periodResponse.promise
    }
    await route.fallback()
  })

  try {
    await openFromNav(page, '순공 통계')
    const dialog = panel(page)
    const selectedDay = dialog.locator('[data-stats-day="2026-12-01"]')
    const detailTitle = dialog.locator('#stats-detail-title')
    const subjects = dialog.locator('.stats-by-subject dt')
    await expect(subjects).toHaveText(['데이터베이스', '알고리즘'])

    const detailRequest = page.waitForRequest(
      (request) => new URL(request.url()).searchParams.get('detailDate') === '2026-12-01',
    )
    await selectedDay.click()
    await detailRequest
    await expect(dialog.locator('.stats-breakdown-grid')).toBeVisible({ timeout: 1500 })
    await expect(detailTitle).toHaveText('기간 전체')
    await expect(subjects).toHaveText(['데이터베이스', '알고리즘'])
    detailResponse.resolve()
    await expect(detailTitle).toHaveText('12월 1일 (화)')
    await expect(subjects).toHaveText(['데이터베이스'])

    const periodRequest = page.waitForRequest(
      (request) => new URL(request.url()).searchParams.get('from') === '2026-11-23',
    )
    await dialog.getByRole('button', { name: '이전 기간' }).click()
    await periodRequest
    await expect(dialog.locator('.stats-chart')).toBeVisible({ timeout: 1500 })
    await expect(dialog.locator('.stats-span')).toHaveText('11월 30일 ~ 12월 6일')
    await expect(dialog.locator('.stats-total strong')).toHaveText('2시간 54분')
    periodResponse.resolve()
    await expect(dialog.locator('.stats-span')).toHaveText('11월 23일 ~ 11월 29일')
    await expect(dialog.locator('.stats-total strong')).toHaveText('52분')
  } finally {
    detailResponse.resolve()
    periodResponse.resolve()
  }
})

test('월간 통계는 잔디 달력으로 보여 줘요', async ({ page }) => {
  await enterYard(page)
  await openFromNav(page, '순공 통계')
  const dialog = panel(page)
  await dialog.getByRole('button', { name: '월간' }).click()
  await expect(dialog.locator('.stats-span')).toHaveText('2026년 12월')
  await expect(dialog.locator('#stats-chart-title')).toHaveText('월간 잔디')
  await expect(dialog.locator('.stats-cell')).toHaveCount(31)
  await expect(dialog.locator('[data-stats-day="2026-12-02"]')).toHaveAttribute('data-level', '3')
  await expect(dialog.locator('[data-stats-day="2026-12-03"]')).toHaveAttribute('data-level', '0')
  await expect(dialog.locator('.stats-legend')).toHaveText(/0분\s*90분 초과/)
  await expect(dialog.getByRole('button', { name: '이번 달' })).toBeVisible()
  await dialog.getByRole('button', { name: '이전 기간' }).click()
  await expect(dialog.locator('.stats-span')).toHaveText('2026년 11월')
  await expect(dialog.locator('.stats-cell')).toHaveCount(30)
})

/**
 * 1. 역전 기간 입력 거부 및 짧은 기간의 일별 막대 표시 확인
 * 2. 긴 기간의 잔디 달력 이동과 조작 후 초점 유지 검증
 * 3. 366일 초과 기간은 표시 월만 요청하고 월 이동 후에도 전체 합계 유지 확인
 */
test('기간 선택: 시작일과 종료일로 조회하고, 일주일보다 길면 잔디 달력과 월 이동을 보여 줘요', async ({
  page,
}) => {
  await enterYard(page)
  await openFromNav(page, '순공 통계')
  const dialog = panel(page)
  await dialog.getByRole('button', { name: '기간 선택' }).click()
  const range = dialog.locator('.stats-range')
  await expect(range).toBeVisible()
  await expect(dialog.locator('.stats-tools .stats-date-nav')).toBeHidden()
  await expect(range.locator('input[name="from"]')).toHaveValue('2026-11-30')
  await expect(range.locator('input[name="to"]')).toHaveValue('2026-12-06')

  await range.locator('input[name="from"]').fill('2026-12-05')
  await range.locator('input[name="to"]').fill('2026-12-01')
  await range.getByRole('button', { name: '조회' }).click()
  expect(await range.locator('input[name="to"]').evaluate((input) => input.validationMessage)).toBe(
    '종료일을 시작일 이후로 정해 주세요.',
  )

  await range.locator('input[name="from"]').fill('2026-12-01')
  await range.locator('input[name="to"]').fill('2026-12-02')
  await range.getByRole('button', { name: '조회' }).click()
  await expect(dialog.locator('.stats-span')).toHaveText('12월 1일 ~ 12월 2일')
  await expect(dialog.locator('#stats-chart-title')).toHaveText('날짜별 순공')
  await expect(dialog.locator('.stats-day-name')).toHaveText(['12/1', '12/2'])

  await range.locator('input[name="from"]').fill('2026-11-20')
  await range.getByRole('button', { name: '조회' }).click()
  await expect(dialog.locator('.stats-span')).toHaveText('11월 20일 ~ 12월 2일')
  await expect(dialog.locator('.stats-total strong')).toHaveText('3시간 46분')
  await expect(dialog.locator('#stats-chart-title')).toHaveText('월간 잔디')
  const monthNav = dialog.locator('.stats-month-nav')
  await expect(monthNav.locator('.stats-calendar-month')).toHaveText('2026년 11월')
  await expect(monthNav.getByRole('button', { name: '이전 달' })).toBeDisabled()
  await expect(dialog.locator('.stats-cell')).toHaveCount(11)
  await monthNav.getByRole('button', { name: '다음 달' }).click()
  await expect(monthNav.locator('.stats-calendar-month')).toHaveText('2026년 12월')
  await expect(dialog.locator('.stats-cell')).toHaveCount(2)
  await expect(monthNav.getByRole('button', { name: '이전 달' })).toBeFocused()

  const january = page.waitForRequest(
    (request) => new URL(request.url()).searchParams.get('calendarMonth') === '2024-01-01',
  )
  await range.locator('input[name="from"]').fill('2024-01-01')
  await range.getByRole('button', { name: '조회' }).click()
  await january
  await expect(dialog.locator('.stats-cell')).toHaveCount(31)
  await expect(dialog.locator('.stats-total strong')).toHaveText('3시간 46분')
  await monthNav.getByRole('button', { name: '다음 달' }).click()
  await expect(dialog.locator('.stats-calendar-month')).toHaveText('2024년 2월')
  await expect(dialog.locator('.stats-cell')).toHaveCount(29)
  await expect(dialog.locator('.stats-total strong')).toHaveText('3시간 46분')
})
