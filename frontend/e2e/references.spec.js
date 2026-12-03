import { expect, test } from '@playwright/test'
import { enterYard, panel, panelTitle, startTraining } from './support.js'

test('복구 예시에서 카메라 판정 예시 장면들을 오가고, 연결되지 않은 버튼은 예시로 꺼 둬요', async ({
  page,
}) => {
  await enterYard(page, { paused: true })
  await startTraining(page, { subject: '알고리즘' })
  await page.clock.fastForward('05:00')
  await page.locator('.session-bar').getByRole('button', { name: '일시정지' }).click()
  await page.locator('.session-bar').getByRole('button', { name: '연무장' }).click()
  await page.locator('.training-actions').getByRole('button', { name: '폐관 수련' }).click()

  const dialog = panel(page)
  await dialog.getByRole('button', { name: '카메라 복구 예시' }).click()
  await expect(panelTitle(page)).toHaveText('복구 확인')
  await expect(dialog).toHaveClass(/side-reference-panel/)
  await expect(dialog.locator('.reference-states button')).toHaveCount(0)
  await dialog
    .locator('.reference-content')
    .getByRole('button', { name: '카메라 확인 후 이어하기' })
    .click()

  await expect(panelTitle(page)).toHaveText('카메라 권한')
  await expect(dialog.locator('.reference-states button')).toHaveText([
    '카메라 권한',
    '카메라 미리보기',
    '재실과 목표',
    '자리 이탈',
    '판정 불가',
    '자동 재개',
    '몰입 보기',
    '폐관 준비로',
  ])
  await dialog
    .locator('.reference-content')
    .getByRole('button', { name: '카메라 권한 요청' })
    .click()
  await expect(panelTitle(page)).toHaveText('카메라 미리보기')
  await expect(dialog.locator('.reference-states [aria-current="page"]')).toHaveText(
    '카메라 미리보기',
  )
  await dialog.locator('.reference-content').getByRole('button', { name: 'AI 수련 시작' }).click()
  await expect(panelTitle(page)).toHaveText('재실과 목표')
  await expect(dialog.locator('.reference-content img')).toHaveAttribute('src', /noon/)
  await expect(
    dialog.locator('.reference-content').getByRole('button', { name: '일시정지 (예시)' }),
  ).toBeDisabled()
  await dialog
    .locator('.reference-content')
    .getByRole('button', { name: /몰입 보기/ })
    .click()
  await expect(panelTitle(page)).toHaveText('몰입 보기')
  await dialog
    .locator('.reference-content')
    .getByRole('button', { name: /몰입 보기 종료/ })
    .click()
  await expect(panelTitle(page)).toHaveText('재실과 목표')

  await dialog.locator('.reference-content').getByRole('button', { name: /출관/ }).click()
  await expect(panelTitle(page)).toHaveText('저장 대기')
  await expect(dialog.locator('.reference-states button').last()).toHaveText('수련록으로')
  await dialog.locator('.reference-content').getByRole('button', { name: '다시 저장' }).click()
  await expect(panelTitle(page)).toHaveText('계획 완료 처리')
  await dialog.locator('.reference-content').getByRole('button', { name: '수련장으로' }).click()
  await expect(dialog).toBeHidden()
})

test('기록 예시에서 수련록으로 돌아가요', async ({ page }) => {
  await enterYard(page, { paused: true })
  await startTraining(page, { subject: '영어' })
  await page.locator('.session-bar').getByRole('button', { name: '일시정지' }).click()
  await page.locator('.session-bar').getByRole('button', { name: '연무장' }).click()
  await page.locator('.training-actions').getByRole('button', { name: '폐관 수련' }).click()
  const dialog = panel(page)
  await dialog.getByRole('button', { name: '카메라 복구 예시' }).click()
  await dialog.locator('.reference-content').getByRole('button', { name: '나중에' }).click()
  await expect(dialog).toBeHidden()

  await page.locator('.training-actions').getByRole('button', { name: '폐관 수련' }).click()
  await dialog.getByRole('button', { name: '카메라 복구 예시' }).click()
  await dialog
    .locator('.reference-content')
    .getByRole('button', { name: '카메라 확인 후 이어하기' })
    .click()
  await dialog.locator('.reference-states').getByRole('button', { name: '자리 이탈' }).click()
  await expect(panelTitle(page)).toHaveText('자리 이탈')
  await dialog.locator('.reference-content').getByRole('button', { name: /출관/ }).click()
  await dialog.locator('.reference-states').getByRole('button', { name: '수련록으로' }).click()
  await expect(panelTitle(page)).toHaveText('수련록')
  await dialog.locator('.reference-states, .record-month').first().waitFor()
  await expect(dialog.locator('#record-day-label')).toHaveText('12월 전체')
})
