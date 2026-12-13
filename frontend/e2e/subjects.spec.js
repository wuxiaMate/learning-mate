import { expect, test } from '@playwright/test'
import { enterYard, openFromNav, panel, panelTitle, selectSubject } from './support.js'

function success(data) {
  return { json: { success: true, data, error: null } }
}

test('계획 편집에서 내 과목을 검색하고 결과가 없으면 등록한 뒤 바로 선택해요', async ({ page }) => {
  const api = await enterYard(page, {
    subjects: [
      { id: 'db', name: '데이터베이스', colorKey: 'INK', sortOrder: 0 },
      { id: 'english', name: '영어 문법', colorKey: 'SAND', sortOrder: 1 },
    ],
  })
  await openFromNav(page, '수련 일정')
  const dialog = panel(page)
  await dialog.locator('[data-schedule-add="2026-12-02"][data-time="15:00"]').click()
  const form = dialog.locator('#schedule-form')
  await form.locator('input[name="name"]').fill('오후 공부')
  const search = form.getByRole('combobox', { name: '과목', exact: true })
  await search.fill('베이스')
  await expect(form.getByRole('listbox', { name: '등록한 과목' }).getByRole('option')).toHaveText(
    '데이터베이스',
  )
  await search.press('ArrowDown')
  await search.press('Enter')
  await expect(search).toHaveValue('데이터베이스')

  await search.fill('네트워크')
  const add = form.getByRole('button', { name: '+ 과목 등록' })
  await add.click()
  const registration = page.getByRole('dialog', { name: '과목 등록' })
  await expect(registration.getByRole('textbox', { name: '과목 이름' })).toHaveValue('네트워크')
  await registration.getByRole('button', { name: '취소' }).click()
  await expect(search).toBeFocused()
  expect(api.subjects.map(({ name }) => name)).toEqual(['데이터베이스', '영어 문법'])

  await add.click()
  await registration.getByLabel('표시 색상').selectOption('CRIMSON')
  await registration.getByRole('button', { name: '등록' }).click()
  await expect(search).toHaveValue('네트워크')
  await expect(form.locator('input[name="name"]')).toHaveValue('오후 공부')
  const subject = api.subjects.find(({ name }) => name === '네트워크')
  expect(subject?.colorKey).toBe('CRIMSON')
  await form.getByRole('button', { name: '저장' }).click()
  await expect(dialog.locator('#journal-schedule-list')).toContainText('네트워크')
  expect(api.plans.find(({ title }) => title === '오후 공부').subjectId).toBe(subject.id)
})

test('빈 과목 탭에서 과목 추가 창에 들어갔다가 목록으로 돌아올 수 있어요', async ({ page }) => {
  await enterYard(page)
  await openFromNav(page, '과목 관리')
  const dialog = panel(page)
  await expect(dialog.getByRole('tab', { name: '과목' })).toHaveAttribute('aria-selected', 'true')
  await expect(dialog.getByText('등록한 과목이 없어요.')).toBeVisible()
  await expect(dialog.getByRole('button', { name: '수정', exact: true })).toHaveCount(0)

  await dialog.getByRole('button', { name: '+ 과목 추가' }).click()
  await expect(panelTitle(page)).toHaveText('과목 추가')
  await expect(dialog.getByRole('textbox', { name: '과목 이름' })).toHaveValue('')
  await expect(dialog.getByRole('button', { name: '저장' })).toBeVisible()
  await dialog.getByRole('button', { name: '취소' }).click()
  await expect(panelTitle(page)).toHaveText('과목 관리')
  await expect(dialog.getByText('등록한 과목이 없어요.')).toBeVisible()
})

test('서버가 정한 순서와 과목색을 표시하고 선택한 행을 수정 창에 불러와요', async ({ page }) => {
  await enterYard(page)
  await page.route('**/api/subjects', (route) =>
    route.fulfill(
      success([
        { id: 'one', name: '운영체제', colorKey: 'INK', sortOrder: 2 },
        { id: 'two', name: '데이터베이스', colorKey: 'CRIMSON', sortOrder: 5 },
      ]),
    ),
  )
  await openFromNav(page, '과목 관리')
  const dialog = panel(page)
  const rows = dialog.getByRole('listitem')
  await expect(rows.locator('strong')).toHaveText(['운영체제', '데이터베이스'])
  await expect(rows.locator('.subject-list-color')).toHaveText(['남색', '적갈'])
  await dialog.getByRole('listitem').filter({ hasText: '데이터베이스' }).getByRole('button').click()
  await expect(panelTitle(page)).toHaveText('과목 수정')
  await expect(dialog.getByRole('textbox', { name: '과목 이름' })).toHaveValue('데이터베이스')
  await expect(dialog.getByRole('combobox', { name: '표시 색상' })).toHaveValue('CRIMSON')
  await expect(dialog.getByRole('button', { name: '저장' })).toBeVisible()
})

test('과목을 추가·수정하고 순서를 바꾼 뒤 확인해서 삭제해요', async ({ page }) => {
  await enterYard(page)
  await openFromNav(page, '과목 관리')
  const dialog = panel(page)
  for (const name of ['물리', '영어']) {
    await dialog.getByRole('button', { name: '+ 과목 추가' }).click()
    await dialog.getByRole('textbox', { name: '과목 이름' }).fill(name)
    await dialog.getByRole('button', { name: '저장' }).click()
    await expect(dialog.getByRole('listitem').filter({ hasText: name })).toBeVisible()
  }
  const row = (name) => dialog.getByRole('listitem').filter({ hasText: name })
  await row('영어').getByRole('button', { name: '수정' }).click()
  await dialog.getByRole('textbox', { name: '과목 이름' }).fill('영문법')
  await dialog.getByRole('combobox', { name: '표시 색상' }).selectOption('CRIMSON')
  await dialog.getByRole('spinbutton', { name: '목록 순서' }).fill('1')
  await dialog.getByRole('button', { name: '저장' }).click()
  await expect(dialog.getByRole('listitem').locator('strong')).toHaveText(['영문법', '물리'])
  await expect(row('영문법')).toContainText('적갈')

  await row('영문법').getByRole('button', { name: '수정' }).click()
  await dialog.getByRole('button', { name: '삭제', exact: true }).click()
  await expect(dialog.getByText('이 과목이 모든 기록과 통계에서 사라져요')).toBeVisible()
  await dialog.locator('[data-catalog-confirm]').click()
  await expect(dialog.getByRole('listitem').locator('strong')).toHaveText(['물리'])
})

test('기록에서 만든 과목을 삭제하고 다시 등록해도 지난 회차는 자유 수련으로 남아요', async ({
  page,
}) => {
  const api = await enterYard(page)
  const dialog = panel(page)
  async function openRecord() {
    await openFromNav(page, '수련록')
    await dialog.locator('[data-record-day][aria-current="date"]').click()
    await dialog.locator('.record-entry', { hasText: 'DB 기출 풀이' }).click()
    await dialog.getByRole('button', { name: '상세히 보기 ›' }).click()
    return dialog.locator('.record-detail-body')
  }

  const body = await openRecord()
  const metrics = body.getByText('실제 순공', { exact: true }).locator('..').locator('dd')
  const reward = body.getByText('수련 내공', { exact: true }).locator('..').locator('dd')
  const oldTime = await metrics.innerText()
  const oldReward = await reward.innerText()
  await body.getByRole('button', { name: '기록 수정' }).click()
  await selectSubject(page, '자료구조', body)
  await body.getByRole('button', { name: '저장' }).click()
  await expect(body.locator('.record-inspect-meta')).toContainText('자료구조')
  const firstId = api.subjects[0].id

  await dialog.getByRole('button', { name: '창 닫기' }).click()
  await openFromNav(page, '과목 관리')
  await dialog.getByRole('listitem').getByRole('button', { name: '수정' }).click()
  await dialog.getByRole('button', { name: '삭제', exact: true }).click()
  await dialog.locator('[data-catalog-confirm]').click()
  await expect(dialog.getByText('등록한 과목이 없어요.')).toBeVisible()
  await dialog.getByRole('button', { name: '+ 과목 추가' }).click()
  await dialog.getByRole('textbox', { name: '과목 이름' }).fill('자료구조')
  await dialog.getByRole('button', { name: '저장' }).click()
  await expect(dialog.getByRole('listitem')).toContainText('자료구조')
  expect(api.subjects[0].id).not.toBe(firstId)

  await page.reload()
  await openRecord()
  await expect(body.locator('.record-inspect-meta')).toContainText('과목 없음 (자유 수련)')
  await expect(metrics).toHaveText(oldTime)
  await expect(reward).toHaveText(oldReward)
})
