import { expect, test } from '@playwright/test'
import { enterYard, openFromNav, panel, panelTitle } from './support.js'

test('시험을 날짜순으로 표시하고 한국 시간 자정이 지나면 지난 시험으로 옮겨요', async ({
  page,
}) => {
  await enterYard(page, {
    time: new Date('2026-12-02T23:59:30+09:00'),
    paused: true,
    exams: [
      { id: 'far', name: '필기 시험', examDate: '2026-12-05', subjectIds: [] },
      { id: 'older', name: '1차 모의고사', examDate: '2026-11-30', subjectIds: [] },
      { id: 'now', name: '실기 시험', examDate: '2026-12-02', subjectIds: [] },
      { id: 'old', name: '2차 모의고사', examDate: '2026-12-01', subjectIds: [] },
    ],
  })
  await openFromNav(page, '과목 관리')
  const dialog = panel(page)
  await dialog.getByRole('tab', { name: '시험' }).click()
  const tab = dialog.getByRole('tabpanel', { name: '시험' })
  await expect(tab.getByRole('listitem').locator('strong')).toHaveText(['실기 시험', '필기 시험'])
  await expect(tab.getByText('D-Day', { exact: true })).toBeVisible()
  await expect(tab.getByText('D-3', { exact: true })).toBeVisible()
  await expect(tab.getByText('2차 모의고사')).toBeHidden()
  await tab.getByText('지난 시험', { exact: true }).click()
  await expect(tab.locator('details strong')).toHaveText(['2차 모의고사', '1차 모의고사'])
  await page.clock.fastForward(60_000)
  await expect(tab.locator('details strong')).toHaveText([
    '실기 시험',
    '2차 모의고사',
    '1차 모의고사',
  ])
  await expect(tab.getByText('D-2', { exact: true })).toBeVisible()
})

test('시험을 등록하고 수정한 다음 숨겨도 계획과 수련록에 이름이 남아요', async ({ page }) => {
  const api = await enterYard(page)
  api.subjects.push(
    { id: 'math', name: '수학', colorKey: 'INK', sortOrder: 0 },
    { id: 'english', name: '영어', colorKey: 'PINE', sortOrder: 1 },
  )
  await openFromNav(page, '과목 관리')
  const dialog = panel(page)
  const openExams = async () => dialog.getByRole('tab', { name: '시험' }).click()
  const examRow = (name) => dialog.getByRole('listitem').filter({ hasText: name })
  await openExams()
  await dialog.getByRole('button', { name: '+ 시험 추가' }).click()
  await expect(panelTitle(page)).toHaveText('시험 추가')
  await dialog.getByLabel('시험 이름').fill(' 자격 시험 ')
  await dialog.getByLabel('시험 날짜').fill('2026-12-05')
  await dialog.getByRole('checkbox', { name: '수학' }).check()
  await dialog.getByRole('checkbox', { name: '영어' }).check()
  await dialog.getByRole('button', { name: '저장' }).click()
  await expect(examRow('자격 시험')).toContainText('수학')
  expect(api.exams[0].subjectIds).toEqual(['math', 'english'])

  await dialog.getByRole('button', { name: '창 닫기' }).click()
  await openFromNav(page, '수련 일정')
  await dialog.locator('[data-schedule-add="2026-12-02"][data-time="15:00"]').click()
  const schedule = dialog.locator('#schedule-form')
  await schedule.getByLabel('계획 이름').fill('시험 대비')
  await schedule.locator('select[name="exam"]').selectOption({ label: '자격 시험' })
  await schedule.getByRole('button', { name: '저장' }).click()
  await expect(dialog.locator('#journal-schedule-list')).toContainText('자격 시험')

  async function openRecord() {
    await openFromNav(page, '수련록')
    await dialog.locator('[data-record-day][aria-current="date"]').click()
    await dialog.locator('.record-entry', { hasText: 'DB 기출 풀이' }).click()
    await dialog.getByRole('button', { name: '상세히 보기 ›' }).click()
    return dialog.locator('.record-detail-body')
  }

  await dialog.getByRole('button', { name: '창 닫기' }).click()
  const record = await openRecord()
  await record.getByRole('button', { name: '기록 수정' }).click()
  await record.locator('select[name="exam"]').selectOption({ label: '자격 시험' })
  await record.getByRole('button', { name: '저장' }).click()
  await expect(record.locator('.record-inspect-meta')).toContainText('자격 시험')

  const otherTab = await page.context().newPage()
  await otherTab.route('**/exam-sync-check', (route) => route.fulfill({ body: '' }))
  await otherTab.goto(new URL('/exam-sync-check', page.url()).href)
  await otherTab.evaluate(() => {
    const key = Object.keys(localStorage).find((item) =>
      item.startsWith('learning-mate-pc-journal-v1:'),
    )
    const journal = JSON.parse(localStorage.getItem(key))
    journal.plans.push({
      id: 'other-tab-plan',
      name: '다른 탭에서 저장한 계획',
      date: '2026-12-02',
      time: '18:00',
      minutes: 20,
    })
    localStorage.setItem(key, JSON.stringify(journal))
  })
  await otherTab.close()

  await dialog.getByRole('button', { name: '창 닫기' }).click()
  await openFromNav(page, '과목 관리')
  await openExams()
  await examRow('자격 시험').getByRole('button', { name: '수정' }).click()
  await expect(panelTitle(page)).toHaveText('시험 수정')
  await expect(dialog.getByRole('checkbox', { name: '수학' })).toBeChecked()
  await dialog.getByLabel('시험 이름').fill('자격 시험 필기')
  await dialog.getByLabel('시험 날짜').fill('2026-12-01')
  await dialog.getByRole('checkbox', { name: '수학' }).uncheck()
  await dialog.getByRole('checkbox', { name: '영어' }).uncheck()
  await dialog.getByRole('button', { name: '저장' }).click()
  await dialog.getByText('지난 시험', { exact: true }).click()
  await examRow('자격 시험 필기').getByRole('button', { name: '수정' }).click()
  expect(api.exams[0].subjectIds).toEqual([])
  await dialog.getByRole('button', { name: '삭제', exact: true }).click()
  await expect(dialog.getByText('연결된 계획과 수련록에는 시험 이름이 남아요.')).toBeVisible()
  await dialog.getByRole('button', { name: '시험 삭제', exact: true }).click()
  await expect(
    dialog.getByRole('tabpanel', { name: '시험' }).getByText('다가오는 시험이 없어요.'),
  ).toBeVisible()
  expect(api.exams).toEqual([])

  await page.reload()
  await openFromNav(page, '수련 일정')
  await expect(dialog.locator('#journal-schedule-list')).toContainText('자격 시험 필기')
  const restoredLocalPlans = await page.evaluate(() => {
    const key = Object.keys(localStorage).find((item) =>
      item.startsWith('learning-mate-pc-journal-v1:'),
    )
    return JSON.parse(localStorage.getItem(key)).plans
  })
  expect(restoredLocalPlans).toContainEqual(expect.objectContaining({ id: 'other-tab-plan' }))
  await dialog.getByRole('button', { name: '창 닫기' }).click()
  await openRecord()
  await expect(record.locator('.record-inspect-meta')).toContainText('자격 시험 필기')
})
