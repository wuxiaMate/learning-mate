import { expect, test } from '@playwright/test'
import {
  chooseTraining,
  enterYard,
  openFromNav,
  panel,
  panelTitle,
  showStatusBoard,
} from './support.js'

test('연무장: 무인 상태판과 수련 현황, 폐관 수련·운기 조식 버튼', async ({ page }) => {
  await enterYard(page)
  await expect(page.locator('main.yard')).toHaveAttribute('aria-label', '화산문파 수련장')
  const status = page.locator('.yard-character-status')
  await expect(status.locator('.yard-character-identity')).toContainText('청연')
  await expect(status.locator('.yard-character-identity')).toContainText('화산문파')
  await expect(status.locator('.yard-rank')).toHaveText('삼류')
  await expect(status.locator('.yard-rank-note')).toHaveText('이류까지 내공 320')

  await showStatusBoard(page)
  const board = page.locator('.yard-plan-board')
  await expect(board.locator('#yard-board-title')).toHaveText('수련 현황')
  await expect(board.locator('#status-today-duration')).toHaveText('1시간 26분')
  await expect(board.locator('#status-goal-notice')).toHaveText('목표까지 34분')
  await expect(board.locator('#status-totals dd')).toHaveText(['2시간 54분', '0일', '2/5 완료'])
  await expect(board.locator('#journal-focus-progress')).toHaveAttribute(
    'value',
    String(86 * 60000),
  )

  await openFromNav(page, '수련')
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
  await showStatusBoard(page)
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

test('홈 상단 아이콘으로 수련 현황판을 켜고 끄며, 새로고침해도 상태를 유지해요', async ({
  page,
}) => {
  await enterYard(page)
  const toggle = page.getByRole('button', { name: '수련 현황', exact: true })
  const board = page.locator('#yard-home-board')
  await expect(toggle).toHaveAttribute('aria-pressed', 'false')
  await expect(board).toHaveCount(0)

  await toggle.click()
  await expect(toggle).toHaveAttribute('aria-pressed', 'true')
  await expect(board.locator('#yard-board-title')).toHaveText('수련 현황')
  await page.reload()
  await expect(board.locator('#status-today-duration')).toHaveText('1시간 26분')

  await openFromNav(page, '수련 일정')
  await expect(panel(page).locator('.yard-plan-board')).toHaveCount(0)
  await panel(page).getByRole('button', { name: '창 닫기' }).click()

  await toggle.click()
  await expect(toggle).toHaveAttribute('aria-pressed', 'false')
  await expect(board).toHaveCount(0)
  await page.reload()
  await expect(page.locator('main.yard')).toBeVisible()
  await expect(board).toHaveCount(0)
})

test.describe('브라우저 시간대가 한국과 다른 경우', () => {
  test.use({ timezoneId: 'America/Los_Angeles' })

  test('한국 날짜가 바뀌면 두루마리에서 어제 시험이 빠져요', async ({ page }) => {
    await enterYard(page, {
      time: new Date('2026-12-02T23:59:30+09:00'),
      paused: true,
      exams: [{ id: 'today', name: '수학 시험', examDate: '2026-12-02', subjectIds: [] }],
    })
    await showStatusBoard(page)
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
  await chooseTraining(page, '폐관 수련')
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

test('하단 7개 메뉴를 손가락과 방향키로 이동하고 선택창을 닫는다', async ({ page }) => {
  await enterYard(page)
  const nav = page.locator('.yard-navigation')
  await expect(nav.locator('button')).toHaveText([
    '일정',
    '기록',
    '통계',
    '수련',
    '퀘스트',
    '랭킹',
    '영웅담',
  ])
  const train = nav.getByRole('button', { name: '수련', exact: true })
  await train.focus()
  await page.keyboard.press('ArrowRight')
  await expect(nav.getByText('퀘스트')).toBeFocused()
  await page.keyboard.press('End')
  await expect(nav.getByText('영웅담')).toBeFocused()
  await page.keyboard.press('Home')
  await expect(nav.getByText('일정')).toBeFocused()
  await train.click()
  await expect(train).toHaveAttribute('aria-current', 'page')
  await expect(panel(page).locator('.close-button')).toBeFocused()
  await page.mouse.click(10, 10)
  await expect(panel(page)).toBeHidden()
  await expect(train).toBeFocused()
})

test('이전 화면, 창 닫기, Esc, 브라우저 뒤로가기로 초점을 되돌린다', async ({ page }) => {
  await enterYard(page)
  await openFromNav(page, '순공 통계')
  await expect(panelTitle(page)).toHaveText('순공 통계')
  await page.keyboard.press('Escape')
  await expect(page.locator('.yard-navigation [data-open="stats"]')).toBeFocused()
  await openFromNav(page, '문파')
  await expect(panelTitle(page)).toHaveText('문파')
  await page.keyboard.press('Escape')
  await expect(page.locator('.room-sign')).toBeFocused()
  await chooseTraining(page, '운기 조식')
  await expect(panelTitle(page)).toHaveText('운기 조식')
  await page.goBack()
  await expect(panelTitle(page)).toHaveText('수련 선택')
  await panel(page).getByRole('button', { name: '창 닫기' }).click()
  await expect(page.locator('.yard-navigation [data-open="training"]')).toBeFocused()
})
