import { expect, test } from '@playwright/test'
import { enterYard, openFromNav, panel, panelTitle } from './support.js'

async function openToday(page) {
  await openFromNav(page, '수련록')
  const dialog = panel(page)
  await dialog.locator('[data-record-day="2026-12-02"]').click()
  return dialog
}

async function openFirstDetail(dialog) {
  await dialog.locator('.record-entry').first().click()
  await dialog.getByRole('button', { name: '상세히 보기 ›' }).click()
  return dialog.locator('.record-detail-body')
}

test('오늘을 먼저 선택해 회차를 보여 주고 이 달 전체와 서버 구간을 불러와요', async ({ page }) => {
  await enterYard(page)
  await openFromNav(page, '수련록')
  const dialog = panel(page)
  await expect(panelTitle(page)).toHaveText('수련록')
  await expect(dialog.locator('.record-month-label')).toHaveText('2026년 12월')
  await expect(dialog.locator('.record-month-grid')).toHaveCSS('border-top-style', 'solid')
  await expect(dialog.locator('[data-record-day="2026-12-09"]')).toHaveCSS(
    'border-top-style',
    'solid',
  )
  expect((await dialog.locator('.record-month-grid > *').count()) % 7).toBe(0)
  await expect(dialog.locator('[data-record-day="2026-12-02"]')).toHaveAttribute(
    'aria-pressed',
    'true',
  )
  await expect(dialog.locator('#record-day-label')).toHaveText('오늘')
  await expect(dialog.locator('#record-total')).toHaveText('1시간 26분')
  await dialog.locator('[data-record-month-all]').click()
  await expect(dialog.locator('#record-day-label')).toHaveText('12월 전체')
  await expect(dialog.locator('#record-total')).toHaveText('2시간 54분')
  const busyDay = dialog.locator('[data-record-day="2026-12-02"]')
  await expect(busyDay).toHaveText('2')
  await expect(busyDay).toHaveAttribute('data-focus-level', '3')
  await expect(busyDay).toHaveAttribute('aria-label', /수련 2회, 순공 1시간 26분/)
  await expect(dialog.locator('[data-record-day="2026-12-03"]')).not.toHaveAttribute(
    'data-focus-level',
  )
  await dialog.locator('[data-record-day="2026-12-02"]').click()
  await expect(dialog.locator('#record-total')).toHaveText('1시간 26분')
  await expect(dialog.locator('.record-entry')).toHaveCount(2)
  await dialog.locator('.record-entry').first().click()
  await expect(dialog.locator('.record-session[open] .record-segments')).toBeVisible()
  await dialog.getByRole('button', { name: '상세히 보기 ›' }).click()
  await expect(dialog.locator('.record-detail-heading h3')).toHaveText('제 3회 수련 · DB 기출 풀이')
  await expect(dialog.locator('.record-state-totals')).toContainText('자리 비움')
  await expect(dialog.locator('.record-events')).toContainText('측정 상태')
  await dialog.getByRole('button', { name: '‹ 수련록' }).click()
  await expect(dialog.locator('.record-session[open]')).toContainText('DB 기출 풀이')
  await expect(dialog.getByRole('button', { name: '상세히 보기 ›' })).toBeFocused()
})

test('다른 달의 요약과 기록 없는 날짜를 확인해요', async ({ page }) => {
  await enterYard(page)
  await openFromNav(page, '수련록')
  const dialog = panel(page)
  await dialog.getByRole('button', { name: '이전 달' }).click()
  await expect(dialog.locator('.record-month-label')).toHaveText('2026년 11월')
  const recordDay = dialog.locator('[data-record-day="2026-11-23"]')
  await expect(recordDay).toHaveAttribute('data-focus-level', '2')
  await expect(recordDay).toHaveAttribute('aria-label', /순공 52분/)
  await expect(dialog.locator('.record-entry')).toHaveCount(0)
  await dialog.locator('[data-record-day="2026-11-24"]').click()
  await expect(dialog.locator('.journal-empty')).toHaveText('이날 남긴 수련 기록이 없어요.')
  await dialog.getByRole('button', { name: '다음 달' }).click()
  await expect(dialog.locator('[data-record-month-all]')).toBeFocused()
})

test('이름을 서버에서 수정해도 순공은 그대로예요', async ({ page }) => {
  const api = await enterYard(page)
  const dialog = await openToday(page)
  const detail = await openFirstDetail(dialog)
  await detail.getByRole('button', { name: '기록 수정' }).click()
  const form = detail.locator('#record-edit-form')
  await expect(form.locator('input[name="name"]')).toBeFocused()
  await expect(form.locator('input[name="tag"]')).toHaveCount(0)
  await form.locator('input[name="name"]').fill('수련 기록 검토')
  await form.getByRole('button', { name: '저장' }).click()
  await expect(detail.locator('h3')).toContainText('수련 기록 검토')
  await expect(detail.locator('.record-detail-metrics')).toContainText('38분')
  expect(api.calls.find(({ type }) => type === 'edit-record').fields).toEqual({
    title: '수련 기록 검토',
    subjectId: null,
    examId: null,
  })
})

test('조건을 함께 적용하고 날짜를 선택한 뒤에만 해당 회차를 읽어요', async ({ page }) => {
  const api = await enterYard(page)
  await openFromNav(page, '기록 찾기')
  const dialog = panel(page)
  const filters = dialog.locator('#record-filters')
  await expect(dialog.locator('#record-day-label')).toHaveText('찾은 기록 (2일)')
  await filters.locator('select[name="month"]').selectOption('')
  await filters.locator('select[name="subject"]').selectOption('none')
  await filters.locator('select[name="kind"]').selectOption('SECLUSION')
  await filters.locator('input[name="title"]').fill('기출')
  await filters.getByRole('button', { name: '조회' }).click()
  await expect(dialog.locator('#record-day-label')).toHaveText('찾은 기록 (1일)')
  expect(api.calls.some(({ type }) => type === 'search-record-day')).toBe(false)
  await dialog.locator('[data-record-search-day="2026-12-02"]').click()
  await expect(dialog.locator('#record-search-day-results .record-entry')).toHaveText([
    /DB 기출 풀이/,
  ])
  await openFirstDetail(dialog)
  await dialog.getByRole('button', { name: '‹ 검색 결과' }).click()
  await expect(filters.locator('input[name="title"]')).toHaveValue('기출')
  await expect(dialog.locator('.record-session[open]')).toContainText('DB 기출 풀이')
})

test('수련 메모를 일반 텍스트로 다시 읽고 비워요', async ({ page }) => {
  await enterYard(page)
  const detail = await openFirstDetail(await openToday(page))
  const memo = '<b>복습</b>\n내일 다시 풀기'
  for (const note of [memo, '']) {
    await detail.getByRole('button', { name: '기록 수정' }).click()
    const input = detail.getByLabel('수련 메모')
    if (!note) await expect(input).toHaveValue(memo)
    await input.fill(note)
    await detail.getByRole('button', { name: '저장' }).click()
    if (note) await expect(detail.locator('.record-note')).toHaveText(memo)
    else await expect(detail.locator('.record-note')).toHaveCount(0)
  }
})
