import { expect, test } from '@playwright/test'
import { enterYard, openFromNav, panel, panelTitle, selectSubject } from './support.js'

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
  const block = '[data-journal-date="2026-12-03"][data-journal-plan="late-plan"]'
  const row = (hour) =>
    dialog.getByRole('row').filter({
      has: page.getByRole('rowheader', { name: hour, exact: true }),
    })
  const lastSegment = row('01:00').locator(block)
  await expect(lastSegment).toHaveCount(1)
  await expect(row('02:00').locator(block)).toHaveCount(0)
  const { start, end } = await lastSegment.evaluate((element) => {
    const cell = element.closest('td')
    const bounds = cell.getBoundingClientRect()
    const segment = element.getBoundingClientRect()
    return {
      start: (segment.top - bounds.top) / cell.clientHeight,
      end: (segment.bottom - bounds.top) / cell.clientHeight,
    }
  })
  expect(start).toBeCloseTo(0, 2)
  expect(end).toBeCloseTo(53 / 60, 2)
  await expect(lastSegment).toHaveCSS('border-inline-start-width', '0px')
  await expect(dialog.locator('.journal-daily')).toHaveCSS('border-inline-start-width', '0px')
})

test('키보드로 오전·오후와 시·분을 입력해 야간 계획을 저장해요', async ({ page }) => {
  await enterYard(page)
  await openFromNav(page, '수련 일정')
  const dialog = panel(page)
  await dialog.locator('[data-schedule-add="2026-12-03"][data-time="10:00"]').click()
  const form = dialog.locator('#schedule-form')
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
  await expect(
    dialog.locator('#journal-schedule-list .plan-task', { hasText: '키보드 야간 계획' }),
  ).toContainText('23:00–다음 날 01:53')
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
  const dayList = dialog.locator('#journal-schedule-list')
  await expect(dayList.getByText('서버 야간 계획')).toBeVisible()
  await expect(dayList).toContainText('20분 / 50분')
  await expect(dayList).toContainText('수련 중')
  await expect(dayList).toContainText('수련 때문에 밀렸어요')
  await expect(dayList).toContainText('계획 없이 한 수련')
  await expect(dayList).toContainText('삭제된 계획 · 숨긴 계획')
  await expect
    .poll(() =>
      dialog.locator('.journal-week-table').evaluate((element) => {
        const first = element.querySelector('.side-week-plan').closest('tr')
        const header = element.querySelector('thead')
        return Math.abs(element.scrollTop - (first.offsetTop - header.offsetHeight))
      }),
    )
    .toBeLessThan(2)
  await dialog.getByRole('button', { name: '목 12/03' }).click()
  await expect(dayList.getByText('서버 야간 계획')).toBeVisible()
  await expect(dayList.getByText('즉석 수련')).toHaveCount(0)
})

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
    '지난 일정',
    '지난 일정',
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
  const api = await enterYard(page, {
    exams: [{ id: 'sql', name: '정보처리기사', examDate: '2026-12-13', subjectIds: [] }],
  })
  await openFromNav(page, '수련 일정')
  const dialog = panel(page)
  const add = dialog.locator('[data-schedule-add="2026-12-02"][data-time="15:00"]')
  await expect(add).toHaveAttribute('aria-label', '12월 2일 (수) 15:00 계획 추가')
  await add.click()

  const form = dialog.locator('#schedule-form')
  const start = timeFields(form, '시작 시각')
  const end = timeFields(form, '종료 시각')
  await expect(form.locator('.journal-editor-title')).toHaveText('계획 추가')
  await expect(form.locator('input[name="name"]')).toBeFocused()
  await expect(form.locator('input[name="date"]')).toHaveValue('2026-12-02')
  await expectTime(start, 'pm', '03', '00')
  await expectTime(end, 'pm', '03', '50')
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
  await expect(dialog.locator('#journal-schedule-list')).toContainText(
    '14:50–15:40자료구조 정리0분 / 50분',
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
  await expect(dialog.locator('.side-week-day[aria-pressed="true"]')).toBeFocused()
})

test('계획을 고치고, 확인한 뒤 지워요', async ({ page }) => {
  const api = await enterYard(page)
  await openFromNav(page, '수련 일정')
  const dialog = panel(page)
  await dialog.locator('#journal-schedule-list .plan-task', { hasText: '백준 DP 3문제' }).click()
  const form = dialog.locator('#schedule-form')
  await expect(form.locator('.journal-editor-title')).toHaveText('계획 수정')
  await expectTime(timeFields(form, '종료 시각'), 'pm', '05', '00')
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

  expect(api.planCalls.at(-1)).toEqual({ method: 'DELETE', id: 'dp', version: 1 })
  await page.reload()
  await openFromNav(page, '수련 일정')
  await expect(dialog.locator('#journal-schedule-list .plan-task')).toHaveCount(4)
  await expect(dialog.locator('#journal-schedule-list')).not.toContainText('백준 DP')
})

test('삭제 후 주간 조회에 실패해도 삭제한 계획은 되살아나지 않아요', async ({ page }) => {
  await enterYard(page)
  await openFromNav(page, '수련 일정')
  const dialog = panel(page)
  const list = dialog.locator('#journal-schedule-list')
  const task = list.getByRole('button', { name: /백준 DP 3문제/ })
  const block = dialog.locator('[data-journal-plan="dp"]')
  await expect(block).toHaveCount(1)
  await task.click()
  await dialog.getByRole('button', { name: '삭제', exact: true }).click()
  await page.route('**/api/plans/schedule?**', (route) => route.abort())
  await dialog
    .locator('.schedule-delete')
    .getByRole('button', { name: '삭제', exact: true })
    .click()

  await expect(list.getByRole('button', { name: '다시 불러오기' })).toBeVisible()
  await expect(task).toHaveCount(0)
  await expect(block).toHaveCount(0)
  await expect(list.getByRole('button', { name: /토익 RC 오답/ })).toBeVisible()
})

test('삭제 응답을 기다리는 동안 다른 날짜를 선택해도 삭제가 반영돼요', async ({ page }) => {
  await enterYard(page)
  await openFromNav(page, '수련 일정')
  const dialog = panel(page)
  const list = dialog.locator('#journal-schedule-list')
  const task = list.getByRole('button', { name: /백준 DP 3문제/ })
  const block = dialog.locator('[data-journal-plan="dp"]')
  await expect(block).toHaveCount(1)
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
    await dialog.getByRole('button', { name: '목 12/03', exact: true }).click()
  } finally {
    pending.resolve()
  }

  await expect(block).toHaveCount(0)
  await expect(dialog.locator('#journal-day-label')).toHaveText('12월 3일 (목)')
  await dialog.getByRole('button', { name: '수 12/02', exact: true }).click()
  await expect(task).toHaveCount(0)
})

test('요일 반복을 등록하고 이후 규칙을 수정한 뒤 하루만 지워요', async ({ page }) => {
  const api = await enterYard(page)
  await openFromNav(page, '수련 일정')
  const dialog = panel(page)
  await dialog.locator('[data-schedule-add="2026-12-03"][data-time="15:00"]').click()
  const form = dialog.locator('#schedule-form')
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
  await dialog.getByRole('button', { name: '금 12/04' }).click()
  await dialog.locator('#journal-schedule-list .plan-task', { hasText: '반복 수학' }).click()
  await form.getByRole('radio', { name: '이후 모두 고치기' }).check()
  await expect(form.getByLabel('시작일', { exact: true })).toHaveValue('2026-12-03')
  await form.getByLabel('계획 이름').fill('반복 수학 새 규칙')
  await fillTime(start, 'pm', '06', '00')
  await fillTime(end, 'pm', '06', '30')
  await form.getByRole('button', { name: '저장' }).click()
  await expect(dialog.locator('#journal-schedule-list')).toContainText('반복 수학 새 규칙')
  expect(api.planCalls[1]).toMatchObject({ method: 'PUT', body: { version: 0 } })

  await dialog.getByRole('button', { name: '토 12/05' }).click()
  await dialog
    .locator('#journal-schedule-list .plan-task', { hasText: '반복 수학 새 규칙' })
    .click()
  await form.getByRole('button', { name: '삭제', exact: true }).click()
  const confirm = form.locator('.schedule-delete')
  await expect(confirm).toContainText('이 날만 지울까요?')
  await confirm.getByRole('button', { name: '삭제', exact: true }).click()
  await expect(dialog.locator('#journal-schedule-list')).not.toContainText('반복 수학 새 규칙')
  await dialog.getByRole('button', { name: '금 12/04' }).click()
  await expect(dialog.locator('#journal-schedule-list')).toContainText('반복 수학 새 규칙')
})

test('이후만 삭제하면 선택한 회차와 그 앞의 계획은 남아요', async ({ page }) => {
  await enterYard(page)
  await openFromNav(page, '수련 일정')
  const dialog = panel(page)
  const form = dialog.locator('#schedule-form')
  const task = dialog
    .locator('#journal-schedule-list')
    .getByRole('button', { name: /반복 편집 연습/ })
  await dialog.locator('[data-schedule-add="2026-12-02"][data-time="18:00"]').click()
  await form.getByLabel('계획 이름').fill('반복 편집 연습')
  await form.getByRole('checkbox', { name: '반복', exact: true }).check()
  await form.getByLabel('반복 종료일').fill('2026-12-06')
  await form.getByRole('button', { name: '저장', exact: true }).click()
  await expect(task).toBeVisible()
  await dialog.getByRole('button', { name: '금 12/04', exact: true }).click()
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
  for (const day of ['토 12/05', '일 12/06']) {
    await dialog.getByRole('button', { name: day, exact: true }).click()
    await expect(task).toHaveCount(0)
  }
  for (const day of ['수 12/02', '목 12/03', '금 12/04']) {
    await dialog.getByRole('button', { name: day, exact: true }).click()
    await expect(task).toBeVisible()
  }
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
