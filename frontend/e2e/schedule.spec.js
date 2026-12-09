import { expect, test } from '@playwright/test'
import { enterYard, openFromNav, panel, panelTitle } from './support.js'

test('주간표와 선택한 날의 일정을 나란히 보여 줘요', async ({ page }) => {
  await enterYard(page)
  await openFromNav(page, '수련 일정')
  const dialog = panel(page)
  await expect(panelTitle(page)).toHaveText('수련 일정')
  await expect(dialog.locator('#journal-date-label')).toHaveText('11월 30일 ~ 12월 6일')
  await expect(dialog.locator('#journal-day-label')).toHaveText('12월 2일 (수)')
  await expect(dialog.locator('.side-week-day[aria-current="date"]')).toHaveText('수 12/02')
  await expect(dialog.locator('#journal-schedule-list .plan-task')).toHaveCount(5)
  await expect(dialog.locator('#journal-schedule-list .plan-task').first()).toContainText(
    '09:30–10:10',
  )
  await expect(dialog.locator('#journal-schedule-list .side-plan-state')).toHaveText([
    '완료',
    '완료',
    '예정',
    '예정',
    '예정',
  ])
  await expect(dialog.locator('#journal-schedule-list .plan-task').nth(2)).toContainText(
    '데이터베이스 / 정보처리기사',
  )
  // 처음 열면 오전 9시 줄부터 보이도록 내려 둬요.
  const scrolled = await dialog
    .locator('.journal-week-table')
    .evaluate((element) => element.scrollTop)
  expect(scrolled).toBeGreaterThan(200)

  await dialog.locator('.side-week-day', { hasText: '목 12/03' }).click()
  await expect(dialog.locator('#journal-day-label')).toHaveText('12월 3일 (목)')
  await expect(dialog.locator('#journal-schedule-list .plan-task')).toHaveCount(1)
  await expect(dialog.locator('.side-week-day[aria-pressed="true"]')).toBeFocused()

  await dialog.getByRole('button', { name: '다음 주' }).click()
  await expect(dialog.locator('#journal-date-label')).toHaveText('12월 7일 ~ 12월 13일')
  await dialog.getByRole('button', { name: '오늘', exact: true }).click()
  await expect(dialog.locator('#journal-day-label')).toHaveText('12월 2일 (수)')
})

test('빈칸의 +로 계획을 추가하고, 겹치면 비어 있는 시각을 제안받아요', async ({ page }) => {
  const api = await enterYard(page)
  await openFromNav(page, '수련 일정')
  const dialog = panel(page)
  const add = dialog.locator('[data-schedule-add="2026-12-02"][data-time="15:00"]')
  await expect(add).toHaveAttribute('aria-label', '12월 2일 (수) 15:00 계획 추가')
  await add.click()

  const form = dialog.locator('#schedule-form')
  await expect(form.locator('.journal-editor-title')).toHaveText('계획 추가')
  await expect(form.locator('input[name="name"]')).toBeFocused()
  await expect(form.locator('input[name="date"]')).toHaveValue('2026-12-02')
  await expect(form.locator('input[name="time"]')).toHaveValue('15:00')
  await expect(form.locator('input[name="end"]')).toHaveValue('15:50')
  await expect(form.locator('input[name="minutes"]')).toHaveValue('50')
  await expect(form.getByRole('button', { name: '삭제' })).toBeHidden()

  await form.locator('input[name="name"]').fill('자료구조 정리')
  await form.locator('input[name="time"]').fill('14:30')
  await form.locator('input[name="end"]').fill('15:20')
  await form.locator('input[name="subject"]').fill('알고리즘')
  await form.locator('select[name="exam"]').selectOption({ label: '정보처리기사' })
  await form.getByRole('button', { name: '저장' }).click()
  await expect(form.locator('.schedule-conflict [role="alert"]')).toHaveText(
    '‘정규화 개념 정리’ (14:00–14:50)과 시간이 겹쳐요.',
  )
  expect(api.subjects).toEqual([])
  await form.getByRole('button', { name: '14:50으로 변경' }).click()
  await expect(form.locator('input[name="time"]')).toHaveValue('14:50')
  await expect(form.locator('input[name="end"]')).toHaveValue('15:40')
  await expect(form.locator('input[name="time"]')).toBeFocused()
  await expect(form.locator('.schedule-conflict')).toBeHidden()

  await form.getByRole('button', { name: '저장' }).click()
  await expect(dialog.locator('.journal-schedule-status')).toHaveText('계획을 저장했어요.')
  await expect(dialog.locator('#journal-schedule-list')).toContainText(
    '14:50–15:40자료구조 정리50분',
  )
  await expect(dialog.locator('#journal-schedule-list')).toContainText('알고리즘 / 정보처리기사')
  await expect(dialog.locator('.side-week-plan', { hasText: '자료구조 정리' })).toHaveCount(1)
  expect(api.subjects).toEqual([expect.objectContaining({ name: '알고리즘' })])
})

test('시간이 맞지 않는 계획과 빈 이름은 저장하지 않아요', async ({ page }) => {
  await enterYard(page)
  await openFromNav(page, '수련 일정')
  const dialog = panel(page)
  await dialog.locator('[data-schedule-add="2026-12-03"][data-time="08:00"]').click()
  const form = dialog.locator('#schedule-form')
  await form.locator('input[name="name"]').fill('   ')
  await form.getByRole('button', { name: '저장' }).click()
  expect(
    await form.locator('input[name="name"]').evaluate((input) => input.validationMessage),
  ).toBe('할 일을 적어 주세요.')
  await form.locator('input[name="name"]').fill('새벽 단어')
  await form.locator('input[name="end"]').fill('07:30')
  await form.getByRole('button', { name: '저장' }).click()
  await expect(form.locator('.schedule-conflict [role="alert"]')).toHaveText(
    '종료 시각은 시작보다 뒤로 잡아 주세요.',
  )
  await expect(form.locator('[data-action="use-free-time"]')).toBeHidden()
  await form.locator('input[name="end"]').fill('08:20')
  await expect(form.locator('.schedule-conflict')).toBeHidden()
  await form.getByRole('button', { name: '저장' }).click()
  await expect(form.locator('.schedule-conflict [role="alert"]')).toHaveText(
    '목표 순공은 일정 시간 안에서 정해 주세요.',
  )
  await form.getByRole('button', { name: '취소' }).click()
  await expect(form).toBeHidden()
  await expect(dialog.locator('.side-week-day[aria-pressed="true"]')).toBeFocused()
})

test('계획을 고치고, 확인한 뒤 지워요', async ({ page }) => {
  await enterYard(page)
  await openFromNav(page, '수련 일정')
  const dialog = panel(page)
  await dialog.locator('#journal-schedule-list .plan-task', { hasText: '백준 DP 3문제' }).click()
  const form = dialog.locator('#schedule-form')
  await expect(form.locator('.journal-editor-title')).toHaveText('계획 수정')
  await expect(form.locator('input[name="end"]')).toHaveValue('17:00')
  await form.locator('input[name="name"]').fill('백준 DP 5문제')
  await form.getByRole('button', { name: '저장' }).click()
  await expect(dialog.locator('#journal-schedule-list')).toContainText('백준 DP 5문제')

  await dialog.locator('#journal-schedule-list .plan-task', { hasText: '백준 DP 5문제' }).click()
  await form.getByRole('button', { name: '삭제' }).click()
  const confirm = form.locator('.schedule-delete')
  await expect(confirm).toContainText(
    '계획을 삭제할까요? 이미 남긴 수련 기록은 수련록에서 볼 수 있어요.',
  )
  await expect(confirm.getByRole('button', { name: '취소' })).toBeFocused()
  await confirm.getByRole('button', { name: '취소' }).click()
  await expect(confirm).toBeHidden()
  await form.getByRole('button', { name: '삭제' }).click()
  await confirm.getByRole('button', { name: '삭제' }).click()
  await expect(dialog.locator('.journal-schedule-status')).toHaveText('계획을 삭제했어요.')
  await expect(dialog.locator('#journal-schedule-list')).not.toContainText('백준 DP')

  await page.keyboard.press('Escape')
  await page.locator('[data-yard-board-step="1"]').click()
  await expect(page.locator('#yard-board-today li')).toHaveCount(2)
})

test('계획에서 폐관 준비를 열면 계획 이름과 과목을 가져와요', async ({ page }) => {
  await enterYard(page)
  await openFromNav(page, '수련 일정')
  const dialog = panel(page)
  await dialog.locator('#journal-schedule-list .plan-task', { hasText: '정규화 개념 정리' }).click()
  await dialog.getByRole('button', { name: '폐관 준비' }).click()
  await expect(panelTitle(page)).toHaveText('폐관 수련')
  await expect(dialog.locator('#selected-task')).toHaveText('정규화 개념 정리')
  await dialog.getByRole('button', { name: '다음' }).click()
  await expect(dialog.locator('input[name="subject"]')).toHaveValue('데이터베이스')
  await expect(dialog.locator('#minutes')).toHaveValue('50')
})
