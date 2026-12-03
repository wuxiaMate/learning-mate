import { expect, test } from '@playwright/test'
import { enterYard, openFromNav, panel, panelTitle } from './support.js'

test('주간 통계: 요일별 막대와 하루 목표선, 날짜를 눌러 과목별·시간대별로 좁혀요', async ({
  page,
}) => {
  await enterYard(page)
  await openFromNav(page, '순공 통계')
  const dialog = panel(page)
  await expect(panelTitle(page)).toHaveText('순공 통계')
  await expect(dialog.locator('.stats-span')).toHaveText('11월 30일 ~ 12월 6일')
  await expect(dialog.locator('.stats-total strong')).toHaveText('2시간 54분')
  await expect(dialog.locator('[data-stats-period="week"]')).toHaveAttribute('aria-pressed', 'true')
  await expect(dialog.locator('#stats-chart-title')).toHaveText('요일별 순공')
  await expect(dialog.locator('.stats-goal-note')).toHaveText('하루 목표 2시간')
  await expect(dialog.locator('.stats-day-value')).toHaveText([
    '–',
    '1시간 28분',
    '1시간 26분',
    '–',
    '–',
    '–',
    '–',
  ])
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
})
