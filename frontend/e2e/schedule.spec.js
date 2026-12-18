import { expect, test } from '@playwright/test'
import {
  addPlanOn,
  dayCards,
  enterYard,
  openFromNav,
  openScheduleDay,
  panel,
  panelTitle,
  selectSubject,
} from './support.js'

function timeFields(form, label) {
  return {
    period: form.getByLabel(`${label} 오전·오후`, { exact: true }),
    hour: form.getByLabel(`${label} 시`, { exact: true }),
    minute: form.getByLabel(`${label} 분`, { exact: true }),
  }
}

async function fillTime(fields, period, hour, minute) {
  await fields.period.selectOption(period)
  await fields.hour.fill(hour)
  await fields.minute.fill(minute)
}

async function expectTime(fields, period, hour, minute) {
  await expect(fields.period).toHaveValue(period)
  await expect(fields.hour).toHaveValue(hour)
  await expect(fields.minute).toHaveValue(minute)
}

// 주간표 열 높이 대비 블록의 시작·끝 위치 (0~1)
function blockRange(block) {
  return block.evaluate((element) => {
    const column = element.parentElement.getBoundingClientRect()
    const bounds = element.getBoundingClientRect()
    return {
      start: (bounds.top - column.top) / column.height,
      end: (bounds.bottom - column.top) / column.height,
    }
  })
}

test('자정을 넘긴 계획은 다음 날 53분 지점에서 끝나요', async ({ page }) => {
  await enterYard(page)
  await page.route('**/api/plans/schedule?**', (route) =>
    route.fulfill({
      json: {
        success: true,
        data: {
          plans: [
            {
              plan: {
                id: 'late-plan',
                title: 'DB 스키마 설계',
                startsAt: '2026-12-02T14:00:00Z',
                endsAt: '2026-12-02T16:53:00Z',
                targetMinutes: 50,
              },
              actualFocusSeconds: 0,
              canDelete: true,
            },
          ],
          unplannedSessions: [],
        },
      },
    }),
  )
  await openFromNav(page, '수련 일정')
  const dialog = panel(page)
  const segment = (day) =>
    dialog.locator(`[data-schedule-day="${day}"] [data-journal-plan="late-plan"]`)
  await expect(segment('2026-12-02')).toHaveCount(1)
  await expect(segment('2026-12-03')).toHaveCount(1)
  await expect(segment('2026-12-04')).toHaveCount(0)

  const first = await blockRange(segment('2026-12-02'))
  expect(first.start).toBeCloseTo(23 / 24, 2)
  expect(first.end).toBeCloseTo(1, 2)
  const last = await blockRange(segment('2026-12-03'))
  expect(last.start).toBeCloseTo(0, 2)
  expect(last.end).toBeCloseTo(113 / 1440, 2)

  await openScheduleDay(page, '2026-12-03')
  await expect(dayCards(page).locator('.day-card', { hasText: 'DB 스키마 설계' })).toContainText(
    '23:00–다음 날 01:53',
  )
})

test('키보드로 오전·오후와 시·분을 입력해 야간 계획을 저장해요', async ({ page }) => {
  await enterYard(page)
  const form = await addPlanOn(page, '2026-12-03')
  await form.getByLabel('계획 이름').fill('키보드 야간 계획')

  const start = timeFields(form, '시작 시각')
  const end = timeFields(form, '종료 시각')
  await start.period.focus()
  await page.keyboard.press('ArrowDown')
  await page.keyboard.press('Tab')
  await expect(start.hour).toBeFocused()
  await page.keyboard.type('11')
  await page.keyboard.press('Tab')
  await expect(start.minute).toBeFocused()
  await page.keyboard.type('00')
  await page.keyboard.press('Tab')
  await expect(end.period).toBeFocused()
  await page.keyboard.press('ArrowDown')
  await page.keyboard.press('ArrowUp')
  await page.keyboard.press('Tab')
  await expect(end.hour).toBeFocused()
  await page.keyboard.type('01')
  await page.keyboard.press('Tab')
  await expect(end.minute).toBeFocused()
  await page.keyboard.type('53')

  await expect(form.getByText('다음 날 01:53에 끝나요.')).toBeVisible()
  await form.getByRole('button', { name: '저장' }).press('Enter')
  await expect(dayCards(page).locator('.day-card', { hasText: '키보드 야간 계획' })).toContainText(
    '23:00–다음 날 01:53',
  )
})

test('서버 주간 일정에서 순공·수련 상태와 계획 없는 수련을 표시해요', async ({ page }) => {
  await enterYard(page)
  await page.route('**/api/plans/schedule?**', (route) =>
    route.fulfill({
      json: {
        success: true,
        data: {
          plans: [
            {
              plan: {
                id: 'server-night',
                title: '서버 야간 계획',
                colorKey: 'NAVY',
                startsAt: '2026-12-02T14:00:00Z',
                endsAt: '2026-12-02T16:30:00Z',
                targetMinutes: 50,
                version: 0,
              },
              actualFocusSeconds: 1200,
              active: true,
              pushed: true,
              canDelete: true,
            },
          ],
          unplannedSessions: [
            {
              id: 'session-alone',
              title: '즉석 수련',
              startedAt: '2026-12-01T22:00:00Z',
              endedAt: '2026-12-01T22:25:00Z',
              focusSeconds: 1200,
            },
            {
              id: 'session-deleted-plan',
              title: '기록이 남은 수련',
              startedAt: '2026-12-02T02:00:00Z',
              endedAt: '2026-12-02T02:25:00Z',
              focusSeconds: 1200,
              deletedPlanTitle: '숨긴 계획',
            },
          ],
        },
      },
    }),
  )
  await openFromNav(page, '수련 일정')
  const dialog = panel(page)
  const planBlock = dialog.locator('[data-schedule-day="2026-12-02"] [data-journal-plan]')
  await expect(planBlock).toHaveCSS('background-color', 'rgb(75, 93, 151)')
  await expect(planBlock).toHaveText('')
  await expect(planBlock).toHaveCSS('border-radius', '0px')
  const unplannedBlocks = dialog.locator('[data-schedule-day="2026-12-02"] .week-board-unplanned')
  await expect(unplannedBlocks).toHaveCount(2)
  await expect(unplannedBlocks.first()).toHaveCSS('background-color', 'rgb(168, 139, 103)')

  await openScheduleDay(page, '2026-12-02')
  const cards = dayCards(page)
  await expect(cards.getByText('서버 야간 계획')).toBeVisible()
  await expect(cards).toContainText('20분 / 50분')
  await expect(cards).toContainText('수련 중')
  await expect(cards).toContainText('수련 때문에 밀렸어요')
  await expect(cards).toContainText('계획 없이 한 수련')
  await expect(cards).toContainText('삭제된 계획 · 숨긴 계획')
  await expect(cards.locator('.day-card').first()).toHaveCSS('box-shadow', 'none')
  await expect(cards.locator('.day-card-record').first()).toHaveCSS('border-style', 'solid')
  await expect(cards.locator('[data-schedule-edit="server-night"]')).toHaveCSS(
    'background-color',
    'rgb(220, 225, 239)',
  )

  await openScheduleDay(page, '2026-12-03')
  await expect(cards.getByText('서버 야간 계획')).toBeVisible()
  await expect(cards.getByText('즉석 수련')).toHaveCount(0)
})

test('주간표는 스크롤 없이 한 화면에 보이고, 날짜를 누르면 하루 일정으로 넘어가요', async ({
  page,
}) => {
  await enterYard(page)
  await openFromNav(page, '수련 일정')
  const dialog = panel(page)
  await expect(panelTitle(page)).toHaveText('수련 일정')
  await expect(dialog.locator('#journal-date-label')).toHaveText('11월 30일 ~ 12월 6일')
  await expect(dialog.locator('.week-board-day[aria-current="date"]')).toHaveText(/수\s*2/)
  await expect(dialog.locator('.week-board-hours li')).toHaveCount(24)
  await expect(dialog.locator('.week-board-block').first()).toHaveText('')
  const overflow = await page
    .locator('#yard-panel > .panel-content')
    .evaluate((element) => element.scrollHeight - element.clientHeight)
  expect(overflow).toBeLessThanOrEqual(1)

  await dialog.locator('[data-schedule-day="2026-12-02"]').click()
  await expect(dialog).toHaveAttribute('data-panel', 'schedule-day')
  await expect(panelTitle(page)).toHaveText('하루 일정')
  await expect(dialog.locator('#schedule-day-label')).toContainText('12월 2일 (수)')
  const cards = dayCards(page).locator('.day-card')
  await expect(cards).toHaveCount(5)
  await expect(cards.first()).toContainText('09:30–10:10')
  await expect(dialog.locator('.day-card-state')).toHaveText([
    '지난 일정',
    '지난 일정',
    '예정',
    '예정',
    '예정',
  ])
  await expect(cards.nth(2)).toContainText('데이터베이스 / 정보처리기사')

  await dialog.getByRole('button', { name: '다음 날' }).click()
  await expect(dialog.locator('#schedule-day-label')).toContainText('12월 3일 (목)')
  await expect(cards).toHaveCount(1)

  await dialog.getByRole('button', { name: '뒤로 가기' }).click()
  await expect(dialog).toHaveAttribute('data-panel', 'schedule')
  await dialog.getByRole('button', { name: '다음 주' }).click()
  await expect(dialog.locator('#journal-date-label')).toHaveText('12월 7일 ~ 12월 13일')
  await dialog.getByRole('button', { name: '오늘', exact: true }).click()
  await expect(dialog.locator('#journal-date-label')).toHaveText('11월 30일 ~ 12월 6일')
})

test('하루 일정에서 계획을 추가하고, 겹치면 비어 있는 시각을 제안받아요', async ({ page }) => {
  const api = await enterYard(page, {
    exams: [{ id: 'sql', name: '정보처리기사', examDate: '2026-12-13', subjectIds: [] }],
  })
  const dialog = panel(page)
  const form = await addPlanOn(page, '2026-12-02')
  const start = timeFields(form, '시작 시각')
  const end = timeFields(form, '종료 시각')
  await expect(form.locator('.journal-editor-title')).toHaveText('계획 추가')
  await expect(form.locator('input[name="name"]')).toBeFocused()
  await expect(form.locator('input[name="date"]')).toHaveValue('2026-12-02')
  await expect(form.locator('input[name="minutes"]')).toHaveValue('50')
  await expect(form.getByRole('button', { name: '삭제' })).toBeHidden()

  await form.locator('input[name="name"]').fill('자료구조 정리')
  await fillTime(start, 'pm', '02', '30')
  await fillTime(end, 'pm', '03', '20')
  await form.locator('select[name="exam"]').selectOption({ label: '정보처리기사' })
  await form.getByRole('button', { name: '저장' }).click()
  await expect(form.locator('.schedule-conflict [role="alert"]')).toHaveText(
    '‘정규화 개념 정리’ (14:00–14:50)과 시간이 겹쳐요.',
  )
  expect(api.subjects).toEqual([])
  await form.getByRole('button', { name: '14:50으로 변경' }).click()
  await expectTime(start, 'pm', '02', '50')
  await expectTime(end, 'pm', '03', '40')
  await expect(start.period).toBeFocused()
  await expect(form.locator('.schedule-conflict')).toBeHidden()

  await selectSubject(page, '알고리즘', form)
  await form.getByRole('button', { name: '저장' }).click()
  await expect(dialog.locator('.journal-schedule-status')).toHaveText('계획을 저장했어요.')
  const card = dayCards(page).locator('.day-card', { hasText: '자료구조 정리' })
  await expect(card).toContainText('14:50–15:40')
  await expect(card).toContainText('0분 / 50분')
  await expect(card).toContainText('알고리즘 / 정보처리기사')
  expect(api.subjects).toEqual([expect.objectContaining({ name: '알고리즘' })])

  await dialog.getByRole('button', { name: '뒤로 가기' }).click()
  await expect(
    dialog.locator('[data-schedule-day="2026-12-02"] .week-board-block[title^="자료구조 정리"]'),
  ).toHaveCount(1)
})

test('시간이 맞지 않는 계획과 빈 이름은 저장하지 않아요', async ({ page }) => {
  await enterYard(page)
  const dialog = panel(page)
  const form = await addPlanOn(page, '2026-12-03', '08:00')
  const end = timeFields(form, '종료 시각')
  await form.locator('input[name="name"]').fill('   ')
  await form.getByRole('button', { name: '저장' }).click()
  expect(
    await form.locator('input[name="name"]').evaluate((input) => input.validationMessage),
  ).toBe('할 일을 적어 주세요.')
  await form.locator('input[name="name"]').fill('새벽 단어')
  await fillTime(end, 'am', '13', '00')
  await form.getByRole('button', { name: '저장' }).click()
  await expect(end.hour).toBeFocused()
  await fillTime(end, 'am', '08', '60')
  await form.getByRole('button', { name: '저장' }).click()
  await expect(end.minute).toBeFocused()
  await fillTime(end, 'am', '08', '00')
  await form.getByRole('button', { name: '저장' }).click()
  await expect(form.locator('.schedule-conflict [role="alert"]')).toHaveText(
    '시작 시각과 종료 시각을 확인해 주세요.',
  )
  await expect(form.locator('[data-action="use-free-time"]')).toBeHidden()
  await fillTime(end, 'am', '08', '20')
  await expect(form.locator('.schedule-conflict')).toBeHidden()
  await form.getByRole('button', { name: '저장' }).click()
  await expect(form.locator('.schedule-conflict [role="alert"]')).toHaveText(
    '목표 순공은 일정 시간 안에서 정해 주세요.',
  )
  await form.getByRole('button', { name: '취소' }).click()
  await expect(form).toBeHidden()
  await expect(dialog.getByRole('button', { name: '+ 이 날 계획 추가' })).toBeFocused()
})

test('계획을 고치고, 확인한 뒤 지워요', async ({ page }) => {
  const api = await enterYard(page)
  const dialog = panel(page)
  const cards = dayCards(page)
  await openScheduleDay(page, '2026-12-02')
  await cards.locator('.day-card', { hasText: '백준 DP 3문제' }).click()
  const form = dialog.locator('#schedule-form')
  await expect(form.locator('.journal-editor-title')).toHaveText('계획 수정')
  await expectTime(timeFields(form, '종료 시각'), 'pm', '05', '00')
  await form.locator('input[name="name"]').fill('백준 DP 5문제')
  await form.getByRole('button', { name: '저장' }).click()
  await expect(cards).toContainText('백준 DP 5문제')

  await cards.locator('.day-card', { hasText: '백준 DP 5문제' }).click()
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
  await expect(cards).not.toContainText('백준 DP')

  expect(api.planCalls.at(-1)).toEqual({ method: 'DELETE', id: 'dp', version: 1 })
  await page.reload()
  await openScheduleDay(page, '2026-12-02')
  await expect(cards.locator('.day-card')).toHaveCount(4)
  await expect(cards).not.toContainText('백준 DP')
})

test('삭제 후 주간 조회에 실패해도 삭제한 계획은 되살아나지 않아요', async ({ page }) => {
  await enterYard(page)
  const dialog = panel(page)
  await openScheduleDay(page, '2026-12-02')
  const cards = dayCards(page)
  const task = cards.getByRole('button', { name: /백준 DP 3문제/ })
  await task.click()
  await dialog.getByRole('button', { name: '삭제', exact: true }).click()
  await page.route('**/api/plans/schedule?**', (route) => route.abort())
  await dialog
    .locator('.schedule-delete')
    .getByRole('button', { name: '삭제', exact: true })
    .click()

  await expect(dialog.getByRole('button', { name: '다시 불러오기' })).toBeVisible()
  await expect(task).toHaveCount(0)
  await expect(cards.getByRole('button', { name: /토익 RC 오답/ })).toBeVisible()
})

test('삭제 응답을 기다리는 동안 다른 날짜로 옮겨도 삭제가 반영돼요', async ({ page }) => {
  await enterYard(page)
  const dialog = panel(page)
  await openScheduleDay(page, '2026-12-02')
  const task = dayCards(page).getByRole('button', { name: /백준 DP 3문제/ })
  const pending = Promise.withResolvers()
  await page.route('**/api/plans/dp?**', async (route) => {
    await pending.promise
    await route.fallback()
  })
  await task.click()
  await dialog.getByRole('button', { name: '삭제', exact: true }).click()
  try {
    const deleting = page.waitForRequest((request) => request.method() === 'DELETE')
    await dialog
      .locator('.schedule-delete')
      .getByRole('button', { name: '삭제', exact: true })
      .click()
    await deleting
    await page.keyboard.press('Escape')
    await dialog.getByRole('button', { name: '다음 날' }).click()
  } finally {
    pending.resolve()
  }

  await expect(dialog.locator('#schedule-day-label')).toContainText('12월 3일 (목)')
  await dialog.getByRole('button', { name: '전날' }).click()
  await expect(dialog.locator('#schedule-day-label')).toContainText('12월 2일 (수)')
  await expect(task).toHaveCount(0)
})

test('요일 반복을 등록하고 이후 규칙을 수정한 뒤 하루만 지워요', async ({ page }) => {
  const api = await enterYard(page)
  const dialog = panel(page)
  const cards = dayCards(page)
  const form = await addPlanOn(page, '2026-12-03')
  const start = timeFields(form, '시작 시각')
  const end = timeFields(form, '종료 시각')
  await form.getByLabel('계획 이름').fill('반복 수학')
  await fillTime(start, 'pm', '02', '00')
  await fillTime(end, 'pm', '02', '30')
  await form.getByLabel('목표 순공 (분)').fill('20')
  await form.getByLabel('계획 색').selectOption('PURPLE')
  await form.getByRole('checkbox', { name: '반복', exact: true }).check()
  await form.getByLabel('반복 방식').selectOption('WEEKLY')
  for (const day of ['목', '금', '토'])
    await form.getByRole('checkbox', { name: day, exact: true }).check()
  await form.getByLabel('반복 종료일').fill('2026-12-05')
  await form.getByRole('button', { name: '저장' }).click()
  await expect(dialog.getByText('겹쳐서 건너뛴 날짜 1개')).toBeVisible()
  await dialog.getByText('겹쳐서 건너뛴 날짜 1개').click()
  await expect(dialog.getByText('2026-12-03', { exact: true })).toBeVisible()
  expect(api.planCalls[0].body).toMatchObject({ repeatType: 'WEEKLY', weekdays: [4, 5, 6] })

  await openScheduleDay(page, '2026-12-04')
  await cards.locator('.day-card', { hasText: '반복 수학' }).click()
  await form.getByRole('radio', { name: '이후 모두 고치기' }).check()
  await expect(form.getByLabel('시작일', { exact: true })).toHaveValue('2026-12-03')
  await form.getByLabel('계획 이름').fill('반복 수학 새 규칙')
  await fillTime(start, 'pm', '06', '00')
  await fillTime(end, 'pm', '06', '30')
  await form.getByRole('button', { name: '저장' }).click()
  await expect(cards).toContainText('반복 수학 새 규칙')
  expect(api.planCalls[1]).toMatchObject({ method: 'PUT', body: { version: 0 } })

  await openScheduleDay(page, '2026-12-05')
  await cards.locator('.day-card', { hasText: '반복 수학 새 규칙' }).click()
  await form.getByRole('button', { name: '삭제', exact: true }).click()
  const confirm = form.locator('.schedule-delete')
  await expect(confirm).toContainText('이 날만 지울까요?')
  await confirm.getByRole('button', { name: '삭제', exact: true }).click()
  await expect(cards).not.toContainText('반복 수학 새 규칙')
  await dialog.getByRole('button', { name: '전날' }).click()
  await expect(cards).toContainText('반복 수학 새 규칙')
})

test('이후만 삭제하면 선택한 회차와 그 앞의 계획은 남아요', async ({ page }) => {
  await enterYard(page)
  const dialog = panel(page)
  const task = dayCards(page).getByRole('button', { name: /반복 편집 연습/ })
  const form = await addPlanOn(page, '2026-12-02', '18:00')
  await form.getByLabel('계획 이름').fill('반복 편집 연습')
  await form.getByRole('checkbox', { name: '반복', exact: true }).check()
  await form.getByLabel('반복 종료일').fill('2026-12-06')
  await form.getByRole('button', { name: '저장', exact: true }).click()
  await expect(task).toBeVisible()
  await openScheduleDay(page, '2026-12-04')
  await task.click()
  await form.getByRole('radio', { name: '이후 모두 고치기' }).check()
  await form.getByRole('button', { name: '이후 일정 삭제', exact: true }).click()
  const confirmation = form.locator('.schedule-delete')
  await expect(confirmation).toContainText('2026-12-05부터')
  await confirmation.getByRole('button', { name: '이후 일정 삭제', exact: true }).click()

  await expect(dialog.locator('.journal-schedule-status')).toHaveText(
    '이후 반복 일정을 삭제했어요.',
  )
  await expect(task).toBeVisible()
  for (const day of ['2026-12-05', '2026-12-06']) {
    await openScheduleDay(page, day)
    await expect(task).toHaveCount(0)
  }
  for (const day of ['2026-12-02', '2026-12-03', '2026-12-04']) {
    await openScheduleDay(page, day)
    await expect(task).toBeVisible()
  }
})

test('계획에서 폐관 준비를 열면 계획 이름과 과목을 가져오고, 뒤로 가면 하루 일정으로 돌아가요', async ({
  page,
}) => {
  await enterYard(page)
  const dialog = panel(page)
  await openScheduleDay(page, '2026-12-02')
  await dayCards(page).locator('.day-card', { hasText: '정규화 개념 정리' }).click()
  await dialog.getByRole('button', { name: '폐관 준비' }).click()
  await expect(panelTitle(page)).toHaveText('폐관 수련')
  await expect(dialog.locator('#selected-task')).toHaveText('정규화 개념 정리')
  await dialog.getByRole('button', { name: '다음' }).click()
  await expect(dialog.locator('input[name="subject"]')).toHaveValue('데이터베이스')
  await expect(dialog.locator('#minutes')).toHaveValue('50')
  await expect
    .poll(async () => {
      if ((await dialog.getAttribute('data-panel')) === 'prepare')
        await dialog.getByRole('button', { name: '뒤로 가기' }).click()
      return dialog.getAttribute('data-panel')
    })
    .toBe('schedule-day')
})
