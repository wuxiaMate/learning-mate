import { expect, test } from '@playwright/test'
import { enterYard, openFromNav, panel, panelTitle } from './support.js'

test('연무장: 무인 상태판과 수련 현황, 폐관 수련·운기 조식 버튼', async ({ page }) => {
  await enterYard(page)
  await expect(page.locator('main.yard')).toHaveAttribute('aria-label', '화산문파 수련장')
  const status = page.locator('.yard-character-status')
  await expect(status.locator('.yard-character-identity')).toContainText('청연')
  await expect(status.locator('.yard-character-identity')).toContainText('화산문파')
  await expect(status.locator('.yard-rank')).toHaveText('삼류')
  await expect(status.locator('.yard-rank-note')).toHaveText('이류까지 내공 320')

  const board = page.locator('.yard-plan-board')
  await expect(board.locator('#yard-board-title')).toHaveText('수련 현황')
  await expect(board.locator('#status-today-duration')).toHaveText('1시간 26분')
  await expect(board.locator('#status-goal-notice')).toHaveText('목표까지 34분')
  await expect(board.locator('#status-totals dd')).toHaveText(['2시간 54분', '0일', '2/5 완료'])
  await expect(board.locator('#journal-focus-progress')).toHaveAttribute(
    'value',
    String(86 * 60000),
  )

  await expect(page.getByRole('button', { name: '폐관 수련' })).toBeVisible()
  await expect(page.getByRole('button', { name: '운기 조식' })).toBeVisible()
})

test('현황판에서 끝나지 않은 오늘의 계획을 시간순으로 보고 수련을 준비해요', async ({ page }) => {
  const api = await enterYard(page, {
    exams: [
      { id: 'later', name: '정보처리기사 실기', examDate: '2026-12-05', subjectIds: [] },
      { id: 'past', name: '지난 모의고사', examDate: '2026-12-01', subjectIds: [] },
      { id: 'today', name: '오늘의 필기 시험', examDate: '2026-12-02', subjectIds: [] },
    ],
  })
  api.plans.find((plan) => plan.id === 'db').actualFocusSeconds = 1200
  api.plans.reverse()
  const board = page.locator('.yard-plan-board')
  const previous = board.locator('[data-yard-board-step="-1"]')
  const next = board.locator('[data-yard-board-step="1"]')
  await expect(previous).toBeDisabled()
  await expect(next).toHaveAttribute('aria-label', '오늘의 계획 보기')

  await next.click()
  await expect(board.locator('#yard-board-title')).toHaveText('오늘의 계획')
  await expect(board.locator('#yard-board-today li')).toHaveText([
    /14:00\s*정규화 개념 정리\s*20분 \/ 50분/,
    /16:20\s*백준 DP 3문제\s*0분 \/ 40분/,
    /20:00\s*토익 RC 오답\s*0분 \/ 30분/,
  ])
  const plan = board.getByRole('button', { name: /정규화 개념 정리/ })
  await plan.click()
  const dialog = panel(page)
  await expect(dialog.locator('#selected-task')).toHaveText('정규화 개념 정리')
  await dialog.getByRole('button', { name: '다음' }).click()
  await expect(dialog.getByLabel('수련 이름')).toHaveValue('정규화 개념 정리')
  await expect(dialog.locator('input[name="subject"]')).toHaveValue('데이터베이스')
  await expect(dialog.getByLabel('준비하는 시험')).toHaveValue('sql')
  await expect(dialog.getByLabel('집중 시간 (분)')).toHaveValue('50')
  await page.keyboard.press('Escape')
  await expect(plan).toBeFocused()

  await next.click()
  await expect(board.locator('#yard-board-title')).toHaveText('다가오는 시험')
  await expect(board.locator('.yard-exam-row')).toHaveText([
    /오늘의 필기 시험\s*D-Day/,
    /정보처리기사 실기\s*D-3/,
  ])
  await expect(next).toBeDisabled()
  await expect(previous).toBeFocused()
  await previous.click()
  await previous.click()
  await expect(board.locator('#yard-board-title')).toHaveText('수련 현황')
})

test.describe('브라우저 시간대가 한국과 다른 경우', () => {
  test.use({ timezoneId: 'America/Los_Angeles' })

  test('한국 날짜가 바뀌면 두루마리에서 어제 시험이 빠져요', async ({ page }) => {
    await enterYard(page, {
      time: new Date('2026-12-02T23:59:30+09:00'),
      paused: true,
      exams: [{ id: 'today', name: '수학 시험', examDate: '2026-12-02', subjectIds: [] }],
    })
    await page.getByRole('button', { name: '오늘의 계획 보기' }).click()
    await page.getByRole('button', { name: '다가오는 시험 보기' }).click()
    const list = page.locator('#yard-board-exams')
    await expect(list.locator('.yard-exam-row')).toHaveText(/수학 시험\s*D-Day/)

    await page.clock.fastForward(60_000)
    await expect(list.getByText('다가오는 시험이 없어요.')).toBeVisible()
  })
})

test('폐관 수련 준비에서 계획 연결을 선택하거나 해제해요', async ({ page }) => {
  await enterYard(page)
  await page.locator('.training-actions').getByRole('button', { name: '폐관 수련' }).click()
  const dialog = panel(page)
  await dialog.getByRole('button', { name: '다음' }).click()
  const plan = dialog.getByLabel('연결할 계획')

  await expect(plan).toHaveValue('')
  await plan.selectOption('dp')
  await expect(dialog.getByLabel('수련 이름')).toHaveValue('백준 DP 3문제')
  await expect(dialog.locator('input[name="subject"]')).toHaveValue('알고리즘')
  await expect(dialog.getByLabel('집중 시간 (분)')).toHaveValue('40')

  await plan.selectOption('')
  await expect(dialog.getByLabel('수련 이름')).toHaveValue('폐관 수련')
  await expect(dialog.getByLabel('집중 시간 (분)')).toHaveValue('50')
})

test('왼쪽 탐색은 접혀 시작하고, 묶음은 하나씩 펼치며, 키보드로 오가요', async ({ page }) => {
  await enterYard(page)
  const toggle = page.locator('.side-toggle')
  const nav = page.locator('#yard-side')
  await expect(nav).toBeHidden()
  await expect(toggle).toHaveAttribute('aria-label', '수련 기능 펼치기')

  await toggle.click()
  await expect(nav).toBeVisible()
  await expect(toggle).toHaveAttribute('aria-expanded', 'true')
  await expect(nav.locator('summary', { hasText: '수련' })).toBeFocused()
  await expect(nav.getByRole('button', { name: '수련 일정' })).toBeVisible()

  await nav.locator('summary', { hasText: '기록' }).click()
  await expect(nav.getByRole('button', { name: '수련록' })).toBeVisible()
  await expect(nav.getByRole('button', { name: '수련 일정' })).toBeHidden()

  await nav.locator('summary', { hasText: '기록' }).focus()
  await page.keyboard.press('ArrowDown')
  await expect(nav.getByRole('button', { name: '수련록' })).toBeFocused()
  await page.keyboard.press('End')
  await expect(nav.getByRole('button', { name: '설정' })).toBeFocused()
  await page.keyboard.press('Home')
  await expect(nav.locator('summary', { hasText: '수련' })).toBeFocused()
  await page.keyboard.press('Escape')
  await expect(nav).toBeHidden()
  await expect(toggle).toBeFocused()
})

test('두루마리는 바깥을 누르거나 Esc로 닫고, 연 자리로 초점이 돌아와요', async ({ page }) => {
  await enterYard(page)
  await openFromNav(page, '순공 통계')
  await expect(panelTitle(page)).toHaveText('순공 통계')
  await expect(
    page.locator('#yard-side').getByRole('button', { name: '순공 통계' }),
  ).toHaveAttribute('aria-current', 'page')
  await expect(page.locator('.close-button')).toBeFocused()
  await page.mouse.click(10, 10)
  await expect(panel(page)).toBeHidden()
  await expect(page.locator('#yard-side').getByRole('button', { name: '순공 통계' })).toBeFocused()

  await page.locator('#yard-side').getByRole('button', { name: '문파' }).click()
  await expect(panelTitle(page)).toHaveText('문파')
  await page.keyboard.press('Escape')
  await expect(panel(page)).toBeHidden()
  await expect(page.locator('#yard-side').getByRole('button', { name: '문파' })).toBeFocused()

  await page.getByRole('button', { name: '운기 조식' }).click()
  await expect(panelTitle(page)).toHaveText('운기 조식')
  await panel(page).getByRole('button', { name: '창 닫기' }).click()
  await expect(page.getByRole('button', { name: '운기 조식' })).toBeFocused()
})
