import { expect, test } from '@playwright/test'
import { enterYard, openFromNav, panel, panelTitle } from './support.js'

test('하루 목표를 바꾸면 현황과 통계에 반영되고, 다시 들어와도 남아 있어요', async ({ page }) => {
  await enterYard(page)
  await openFromNav(page, '설정')
  const dialog = panel(page)
  await expect(panelTitle(page)).toHaveText('설정')
  await expect(dialog.locator('.settings-group h3')).toHaveText([
    '순공 기준',
    '자리 이탈',
    '화면',
    '내 계정',
  ])
  const goal = dialog.getByRole('spinbutton', { name: '하루 순공 목표 (분)' })
  await expect(goal).toHaveValue('120')
  await expect(dialog.getByRole('spinbutton', { name: '자리 이탈 기준 (초)' })).toHaveValue('20')
  await expect(dialog.getByRole('switch', { name: '돌아오면 자동 재개' })).toBeChecked()
  await goal.fill('90')
  await dialog.getByRole('button', { name: '적용' }).click()
  await expect(dialog.locator('#settings-status')).toHaveText('적용했어요.')
  await page.keyboard.press('Escape')
  await expect(page.locator('#status-goal-notice')).toHaveText('목표까지 4분')

  await openFromNav(page, '순공 통계')
  await expect(dialog.locator('.stats-goal-note')).toHaveText('하루 목표 1시간 30분')

  await page.reload()
  await openFromNav(page, '설정')
  await expect(dialog.getByRole('spinbutton', { name: '하루 순공 목표 (분)' })).toHaveValue('90')
})

test('글자와 버튼을 진하게 하면 연무장에 고대비를 적용해요', async ({ page }) => {
  await enterYard(page)
  await openFromNav(page, '설정')
  const dialog = panel(page)
  await dialog.getByRole('switch', { name: '글자와 버튼을 진하게' }).check()
  await expect(page.locator('main.yard')).not.toHaveClass(/high-contrast/)
  await dialog.getByRole('button', { name: '적용' }).click()
  await expect(page.locator('main.yard')).toHaveClass(/high-contrast/)
})

test('집계 시간대를 바꾸면 기록 날짜를 그 시간대로 셈해요', async ({ page }) => {
  await enterYard(page)
  await openFromNav(page, '설정')
  const dialog = panel(page)
  await dialog.locator('select[name="timezone"]').selectOption('America/Los_Angeles')
  await dialog.getByRole('button', { name: '적용' }).click()
  await page.keyboard.press('Escape')
  // 서울 오후 1시는 로스앤젤레스 전날 밤 8시예요: 12월 1일(현지)의 기록 3건이 오늘이 돼요.
  await expect(page.locator('#status-today-duration')).toHaveText('2시간 11분')
  await expect(page.locator('#status-goal-notice')).toHaveText('오늘 목표 달성')
})

test('전체 화면 버튼은 지금 상태를 보여 주고 바꿔요', async ({ page }) => {
  await enterYard(page)
  await openFromNav(page, '설정')
  const dialog = panel(page)
  const button = dialog.locator('[data-action="fullscreen"]')
  await expect(button).toHaveText('켜기')
  await expect(button).toHaveAttribute('aria-label', '전체 화면 켜기')
  await button.click()
  await expect
    .poll(async () => {
      const label = (await button.textContent()).trim()
      const status = (await dialog.locator('#settings-status').textContent()).trim()
      return label === '끄기' || status === '전체 화면으로 전환할 수 없어요.'
    })
    .toBe(true)
})
